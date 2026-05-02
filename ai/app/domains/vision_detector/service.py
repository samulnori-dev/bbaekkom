import base64
import io
import logging
from threading import Lock
from typing import Any

import numpy as np
from fastapi import UploadFile
from PIL import Image, ImageOps, UnidentifiedImageError
from starlette.concurrency import run_in_threadpool

from app.core.config import settings
from app.core.exceptions import VisionModelException, VisionValidationException
from app.domains.vision_detector.schemas import (
    BoundingBox,
    CandidateImage,
    ObjectCandidate,
    ObjectCandidateExtractionData,
    ObjectCandidateExtractionResponse,
)

logger = logging.getLogger(__name__)

SUPPORTED_IMAGE_TYPES = {
    "image/jpeg",
    "image/jpg",
    "image/png",
    "image/webp",
}

_model: Any | None = None
_model_lock = Lock()
_inference_lock = Lock()


async def extract_object_candidates(file: UploadFile) -> ObjectCandidateExtractionResponse:
    image_bytes = await _read_upload_image(file)
    image = _load_image(image_bytes)
    original_width, original_height = image.size
    resized_image = _resize_image(image, settings.vision_detector_image_size)

    candidates = await run_in_threadpool(
        _detect_and_build_candidates,
        resized_image,
        original_width,
        original_height,
    )

    return ObjectCandidateExtractionResponse(
        status=200,
        message="객체 후보 추출 성공",
        data=ObjectCandidateExtractionData(
            imageWidth=resized_image.width,
            imageHeight=resized_image.height,
            originalImageWidth=original_width,
            originalImageHeight=original_height,
            model=settings.vision_detector_model,
            candidates=candidates,
        ),
    )


async def _read_upload_image(file: UploadFile) -> bytes:
    if file is None:
        raise VisionValidationException(message="이미지 파일은 필수입니다.")

    content_type = _normalize_content_type(file.content_type)
    if content_type not in SUPPORTED_IMAGE_TYPES:
        raise VisionValidationException(
            message="지원하지 않는 이미지 형식입니다.",
            data={
                "contentType": file.content_type,
                "supportedContentTypes": sorted(SUPPORTED_IMAGE_TYPES),
            },
        )

    image_bytes = await file.read()
    if not image_bytes:
        raise VisionValidationException(message="이미지 파일이 비어 있습니다.")

    if len(image_bytes) > settings.vision_detector_max_image_bytes:
        raise VisionValidationException(
            message="이미지 파일 크기가 허용 범위를 초과했습니다.",
            data={
                "maxBytes": settings.vision_detector_max_image_bytes,
                "actualBytes": len(image_bytes),
            },
        )

    return image_bytes


def _load_image(image_bytes: bytes) -> Image.Image:
    try:
        image = Image.open(io.BytesIO(image_bytes))
        image = ImageOps.exif_transpose(image)
        return image.convert("RGB")
    except UnidentifiedImageError as exc:
        raise VisionValidationException(message="이미지 파일을 해석할 수 없습니다.") from exc


def _resize_image(image: Image.Image, max_size: int) -> Image.Image:
    if max(image.size) <= max_size:
        return image

    resized = image.copy()
    resized.thumbnail((max_size, max_size), Image.Resampling.LANCZOS)
    return resized


def _detect_and_build_candidates(
    image: Image.Image,
    original_width: int,
    original_height: int,
) -> list[ObjectCandidate]:
    with _inference_lock:
        detections = _predict_candidates(image)
        return _build_candidates(image, detections, original_width, original_height)


def _predict_candidates(image: Image.Image):
    model = _get_model()
    predict_kwargs: dict[str, Any] = {
        "source": np.array(image),
        "imgsz": settings.vision_detector_image_size,
        "conf": settings.vision_detector_confidence_threshold,
        "verbose": False,
    }
    if settings.vision_detector_device:
        predict_kwargs["device"] = settings.vision_detector_device

    try:
        results = model.predict(**predict_kwargs)
    except Exception as exc:
        logger.exception("Vision detector inference failed.")
        raise VisionModelException(
            message="객체 후보 추출 중 오류가 발생했습니다.",
            data={"model": settings.vision_detector_model},
        ) from exc

    if not results:
        return None
    return results[0]


def _get_model():
    global _model

    if _model is not None:
        return _model

    with _model_lock:
        if _model is not None:
            return _model

        try:
            from ultralytics import YOLO

            _model = YOLO(settings.vision_detector_model)
            return _model
        except Exception as exc:
            logger.exception("Vision detector model loading failed.")
            raise VisionModelException(
                message="객체 후보 추출 모델을 로드할 수 없습니다.",
                data={"model": settings.vision_detector_model},
            ) from exc


def _build_candidates(
    image: Image.Image,
    result,
    original_width: int,
    original_height: int,
) -> list[ObjectCandidate]:
    if result is None or result.boxes is None or result.masks is None:
        return []

    boxes = result.boxes
    masks = result.masks
    if len(boxes) == 0 or masks.data is None:
        return []

    max_candidates = max(1, settings.vision_detector_max_candidates)
    ordered_indices = _sort_detection_indices(boxes, image.width, image.height)[:max_candidates]

    candidates: list[ObjectCandidate] = []
    for index in ordered_indices:
        confidence = float(boxes.conf[index].item())
        class_id = int(boxes.cls[index].item())
        object_name = str(result.names.get(class_id, class_id))
        bounding_box = _extract_bounding_box(boxes.xyxy[index], image.width, image.height)
        original_bounding_box = _scale_bounding_box(
            bounding_box,
            source_width=image.width,
            source_height=image.height,
            target_width=original_width,
            target_height=original_height,
        )
        mask = _extract_mask(masks.data[index], image.size)

        candidates.append(
            ObjectCandidate(
                objectName=object_name,
                confidence=round(confidence, 4),
                boundingBox=bounding_box,
                originalBoundingBox=original_bounding_box,
                cutoutImage=_create_cutout_image(image, mask, bounding_box),
                maskImage=_create_mask_image(mask)
                if settings.vision_detector_include_mask_image
                else None,
            )
        )

    return candidates


def _sort_detection_indices(boxes, image_width: int, image_height: int) -> list[int]:
    confidences = boxes.conf.detach().cpu().numpy()
    xyxy_boxes = boxes.xyxy.detach().cpu().numpy()
    image_area = image_width * image_height

    scores = []
    for index, box in enumerate(xyxy_boxes):
        x1, y1, x2, y2 = box.tolist()
        center_score = _calculate_center_score(
            x1=x1,
            y1=y1,
            x2=x2,
            y2=y2,
            image_width=image_width,
            image_height=image_height,
        )
        size_score = _calculate_size_score(
            x1=x1,
            y1=y1,
            x2=x2,
            y2=y2,
            image_area=image_area,
        )
        score = (center_score * 0.5) + (float(confidences[index]) * 0.4) + (size_score * 0.1)
        scores.append((index, score))

    return [index for index, _ in sorted(scores, key=lambda item: item[1], reverse=True)]


def _extract_bounding_box(box, image_width: int, image_height: int) -> BoundingBox:
    x1, y1, x2, y2 = box.detach().cpu().numpy().tolist()
    left = _clamp_int(round(x1), 0, image_width - 1)
    top = _clamp_int(round(y1), 0, image_height - 1)
    right = _clamp_int(round(x2), left + 1, image_width)
    bottom = _clamp_int(round(y2), top + 1, image_height)

    return BoundingBox(
        x=left,
        y=top,
        width=right - left,
        height=bottom - top,
    )


def _scale_bounding_box(
    bounding_box: BoundingBox,
    source_width: int,
    source_height: int,
    target_width: int,
    target_height: int,
) -> BoundingBox:
    scale_x = target_width / source_width if source_width > 0 else 1
    scale_y = target_height / source_height if source_height > 0 else 1

    left = _clamp_int(round(bounding_box.x * scale_x), 0, target_width - 1)
    top = _clamp_int(round(bounding_box.y * scale_y), 0, target_height - 1)
    right = _clamp_int(round((bounding_box.x + bounding_box.width) * scale_x), left + 1, target_width)
    bottom = _clamp_int(round((bounding_box.y + bounding_box.height) * scale_y), top + 1, target_height)

    return BoundingBox(
        x=left,
        y=top,
        width=right - left,
        height=bottom - top,
    )


def _extract_mask(mask_tensor, image_size: tuple[int, int]) -> Image.Image:
    mask_array = mask_tensor.detach().cpu().numpy()
    mask_array = (mask_array > 0.5).astype(np.uint8) * 255
    mask = Image.fromarray(mask_array, mode="L")
    if mask.size != image_size:
        mask = mask.resize(image_size, Image.Resampling.NEAREST)
    return mask


def _create_cutout_image(
    image: Image.Image,
    mask: Image.Image,
    bounding_box: BoundingBox,
) -> CandidateImage:
    rgba = image.convert("RGBA")
    rgba.putalpha(mask)

    cropped = rgba.crop((
        bounding_box.x,
        bounding_box.y,
        bounding_box.x + bounding_box.width,
        bounding_box.y + bounding_box.height,
    ))
    return _encode_png(cropped)


def _create_mask_image(mask: Image.Image) -> CandidateImage:
    return _encode_png(mask)


def _encode_png(image: Image.Image) -> CandidateImage:
    buffer = io.BytesIO()
    image.save(buffer, format="PNG")
    encoded = base64.b64encode(buffer.getvalue()).decode("utf-8")
    return CandidateImage(
        contentType="image/png",
        encoding="base64",
        base64=encoded,
    )


def _clamp_int(value: int, minimum: int, maximum: int) -> int:
    return max(minimum, min(value, maximum))


def _normalize_content_type(content_type: str | None) -> str:
    if not content_type:
        return ""
    return content_type.split(";", 1)[0].strip().lower()


def _calculate_center_score(
    x1: float,
    y1: float,
    x2: float,
    y2: float,
    image_width: int,
    image_height: int,
) -> float:
    object_center_x = (x1 + x2) / 2
    object_center_y = (y1 + y2) / 2
    image_center_x = image_width / 2
    image_center_y = image_height / 2

    distance = np.hypot(object_center_x - image_center_x, object_center_y - image_center_y)
    max_distance = np.hypot(image_center_x, image_center_y)
    if max_distance == 0:
        return 0.0

    return float(max(0.0, 1.0 - (distance / max_distance)))


def _calculate_size_score(
    x1: float,
    y1: float,
    x2: float,
    y2: float,
    image_area: int,
) -> float:
    if image_area <= 0:
        return 0.0

    object_area = max(0.0, x2 - x1) * max(0.0, y2 - y1)
    return float(min(1.0, object_area / image_area))
