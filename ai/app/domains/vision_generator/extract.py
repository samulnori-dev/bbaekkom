from __future__ import annotations

import argparse
import json
from pathlib import Path
from typing import Any

import cv2
import numpy as np
from PIL import Image


PART_ROLES = ["left_eye", "right_eye", "nose", "mouth"]
SUPPORTED_EXTENSIONS = {".png", ".jpg", ".jpeg", ".webp"}
ROLE_TO_METADATA_KEY = {
    "left_eye": "leftEye",
    "right_eye": "rightEye",
    "nose": "nose",
    "mouth": "mouth",
}
EMOTION_SUFFIXES = ("Happy", "Angry", "Cry", "Boring", "Laughing")


def default_expression_root() -> Path:
    return Path(__file__).resolve().parents[5] / "expression"


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Split expression images into left eye, right eye, nose, and mouth parts."
    )
    parser.add_argument(
        "--root",
        default=default_expression_root(),
        type=Path,
        help="Expression root directory. Each personality folder can contain images directly or in a before directory.",
    )
    parser.add_argument(
        "--output-name",
        default="after",
        help="Directory name for generated part prefabs under each personality folder.",
    )
    return parser.parse_args()


def make_face_mask(image: Image.Image) -> np.ndarray:
    rgba = np.array(image.convert("RGBA"))
    rgb = rgba[:, :, :3]
    alpha = rgba[:, :, 3]

    # 투명 배경 PNG는 알파를 먼저 활용한다.
    if float(np.mean(alpha > 10)) < 0.98:
        return alpha > 10

    gray = (
        rgb[:, :, 0].astype(np.float32) * 0.299
        + rgb[:, :, 1].astype(np.float32) * 0.587
        + rgb[:, :, 2].astype(np.float32) * 0.114
    )
    hsv = cv2.cvtColor(rgb, cv2.COLOR_RGB2HSV)

    # 눈/코는 보통 배경보다 어둡고, 입은 붉은 계열일 수 있다.
    dark_threshold = min(max(float(np.percentile(gray, 5)) + 8.0, 45.0), 130.0)
    dark_mask = gray <= dark_threshold

    hue = hsv[:, :, 0]
    red_mask = (
        ((hue < 12) | (hue > 165))
        & (hsv[:, :, 1] > 45)
        & (rgb[:, :, 0].astype(np.int16) > rgb[:, :, 1].astype(np.int16) + 8)
        & (gray < 190)
    )

    mask = np.logical_or(dark_mask, red_mask).astype(np.uint8)
    kernel = cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (3, 3))
    mask = cv2.morphologyEx(mask, cv2.MORPH_OPEN, kernel)
    mask = cv2.morphologyEx(mask, cv2.MORPH_CLOSE, kernel)
    return mask.astype(bool)


def extract_components(mask: np.ndarray) -> list[dict[str, Any]]:
    height, width = mask.shape
    num_labels, labels, stats, _ = cv2.connectedComponentsWithStats(
        mask.astype(np.uint8),
        connectivity=8,
    )
    min_area = max(30, int(width * height * 0.00018))
    components: list[dict[str, Any]] = []

    for index in range(1, num_labels):
        x, y, component_width, component_height, area = stats[index]
        touches_border = (
            x <= 1
            or y <= 1
            or x + component_width >= width - 1
            or y + component_height >= height - 1
        )
        if touches_border or area < min_area:
            continue

        components.append(
            {
                "id": index,
                "x": int(x),
                "y": int(y),
                "width": int(component_width),
                "height": int(component_height),
                "area": int(area),
                "cx": float(x + component_width / 2),
                "cy": float(y + component_height / 2),
                "bottom": int(y + component_height),
                "mask": labels == index,
            }
        )

    return components


def classify_components(
    components: list[dict[str, Any]],
    canvas_width: int,
) -> dict[str, list[dict[str, Any]]]:
    if len(components) < 4:
        return {}

    mid_x = canvas_width / 2

    # 입은 얼굴 요소 중 가장 아래쪽에 있는 파츠다.
    mouth = max(
        components,
        key=lambda component: (
            component["cy"],
            component["bottom"],
            component["width"],
            component["area"],
        ),
    )
    remaining = [component for component in components if component["id"] != mouth["id"]]
    if len(remaining) < 3:
        return {}

    # 코는 보통 좌우 눈 사이의 중앙에 있으므로 중앙 위치를 우선한다.
    nose = min(
        remaining,
        key=lambda component: (
            abs(component["cx"] - mid_x),
            abs(component["cy"] - mouth["cy"]),
            component["area"],
        ),
    )
    eye_candidates = [
        component for component in remaining if component["id"] != nose["id"]
    ]

    split_x = nose["cx"]
    left_eye = [component for component in eye_candidates if component["cx"] < split_x]
    right_eye = [component for component in eye_candidates if component["cx"] >= split_x]

    # 비대칭 표정에서 중앙 분리가 실패하면 x좌표 순서로 나눈다.
    if not left_eye or not right_eye:
        sorted_eyes = sorted(eye_candidates, key=lambda component: component["cx"])
        midpoint = max(1, len(sorted_eyes) // 2)
        left_eye = sorted_eyes[:midpoint]
        right_eye = sorted_eyes[midpoint:]

    if not left_eye or not right_eye:
        return {}

    return {
        "left_eye": left_eye,
        "right_eye": right_eye,
        "nose": [nose],
        "mouth": [mouth],
    }


def save_part(
    image: Image.Image,
    components: list[dict[str, Any]],
    output_path: Path,
    padding: int = 4,
) -> dict[str, int] | None:
    rgba = np.array(image.convert("RGBA"))
    union_mask = np.zeros(rgba.shape[:2], dtype=bool)
    for component in components:
        union_mask |= component["mask"]

    if not np.any(union_mask):
        return None

    ys, xs = np.where(union_mask)
    x1 = max(0, int(xs.min()) - padding)
    y1 = max(0, int(ys.min()) - padding)
    x2 = min(rgba.shape[1], int(xs.max()) + 1 + padding)
    y2 = min(rgba.shape[0], int(ys.max()) + 1 + padding)

    part = rgba.copy()
    part[:, :, 3] = np.where(union_mask, 255, 0).astype(np.uint8)
    cropped_part = _remove_background_residue(part[y1:y2, x1:x2])
    Image.fromarray(cropped_part).save(output_path)

    return {
        "x": x1,
        "y": y1,
        "width": x2 - x1,
        "height": y2 - y1,
        "center_x": x1 + (x2 - x1) // 2,
        "center_y": y1 + (y2 - y1) // 2,
    }


def _remove_background_residue(crop_rgba: np.ndarray) -> np.ndarray:
    cleaned = crop_rgba.copy()
    if cleaned.size == 0:
        return cleaned

    alpha = cleaned[:, :, 3]
    if not np.any(alpha > 0):
        return cleaned

    rgb = cleaned[:, :, :3].astype(np.int16)
    height, width = alpha.shape
    edge_rgb = np.concatenate(
        [rgb[0, :, :], rgb[-1, :, :], rgb[:, 0, :], rgb[:, -1, :]],
        axis=0,
    )
    edge_color = np.median(edge_rgb, axis=0)
    distance = np.linalg.norm(rgb - edge_color, axis=2)
    edge_distance = np.linalg.norm(edge_rgb - edge_color, axis=1)
    threshold = max(30.0, float(np.percentile(edge_distance, 85)) + 18.0)

    bg_candidate = np.logical_and(alpha > 0, distance <= threshold).astype(np.uint8)
    num_labels, labels, _, _ = cv2.connectedComponentsWithStats(bg_candidate, connectivity=8)
    if num_labels > 1:
        edge_labels = set(labels[0, :].tolist())
        edge_labels.update(labels[-1, :].tolist())
        edge_labels.update(labels[:, 0].tolist())
        edge_labels.update(labels[:, -1].tolist())
        edge_labels.discard(0)
        if edge_labels:
            cleaned[np.isin(labels, list(edge_labels)), 3] = 0

    alpha = cleaned[:, :, 3]
    rgb_u8 = cleaned[:, :, :3]
    hsv = cv2.cvtColor(rgb_u8, cv2.COLOR_RGB2HSV)
    hue = hsv[:, :, 0]
    saturation = hsv[:, :, 1]
    value = hsv[:, :, 2]

    green_residue = (
        (alpha > 0)
        & (hue >= 35)
        & (hue <= 95)
        & (saturation >= 25)
        & (value >= 20)
        & (rgb_u8[:, :, 1].astype(np.int16) >= rgb_u8[:, :, 0].astype(np.int16) + 5)
        & (rgb_u8[:, :, 1].astype(np.int16) >= rgb_u8[:, :, 2].astype(np.int16) + 4)
    )
    olive_residue = (
        (alpha > 0)
        & (hue >= 25)
        & (hue <= 95)
        & (saturation >= 35)
        & (value <= 95)
        & (rgb_u8[:, :, 2] <= 28)
    )
    transparent_zone = (alpha == 0).astype(np.uint8)
    edge_zone = cv2.dilate(
        transparent_zone,
        cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (7, 7)),
        iterations=1,
    ).astype(bool)
    cleaned[(green_residue | olive_residue) & edge_zone, 3] = 0

    cleaned[cleaned[:, :, 3] == 0, :3] = 0
    return cleaned


def expression_name_for_source(personality: str, source_stem: str) -> str:
    if source_stem == personality:
        return f"{personality}Happy"

    for suffix in EMOTION_SUFFIXES:
        if source_stem.endswith(suffix):
            return f"{personality}{suffix}"

    return f"{personality}Happy"


def process_image(image_path: Path, output_dir: Path, output_stem: str) -> dict[str, Any]:
    image = Image.open(image_path).convert("RGBA")
    mask = make_face_mask(image)
    components = extract_components(mask)
    groups = classify_components(components, image.width)
    if not groups:
        raise ValueError(
            f"left_eye/right_eye/nose/mouth 분리에 실패했습니다. components={len(components)}"
        )

    parts: dict[str, Any] = {}
    for role in PART_ROLES:
        file_name = f"{output_stem}_{role}.png"
        bbox = save_part(image, groups[role], output_dir / file_name)
        if bbox is None:
            raise ValueError(f"{role} 저장에 실패했습니다.")
        parts[role] = {
            "file": file_name,
            "role": role,
            "bbox": bbox,
            "pivot": {
                "x": bbox["width"] // 2,
                "y": bbox["height"] // 2,
            },
        }

    return {
        "source": image_path.name,
        "parts": parts,
    }


def detect_eye_core(image_path: Path) -> dict[str, int] | None:
    image = Image.open(image_path).convert("RGBA")
    rgba = np.array(image)
    alpha_mask = rgba[:, :, 3] > 10
    if not np.any(alpha_mask):
        return None

    rgb = rgba[:, :, :3].astype(np.float32)
    gray = rgb[:, :, 0] * 0.299 + rgb[:, :, 1] * 0.587 + rgb[:, :, 2] * 0.114
    visible_gray = gray[alpha_mask]
    threshold = min(145.0, float(np.percentile(visible_gray, 55)))
    dark_mask = np.logical_and(alpha_mask, gray <= threshold).astype(np.uint8)

    num_labels, labels, stats, _ = cv2.connectedComponentsWithStats(
        dark_mask,
        connectivity=8,
    )
    min_area = max(20, int(image.width * image.height * 0.002))
    components: list[dict[str, float]] = []
    for index in range(1, num_labels):
        x, y, width, height, area = stats[index]
        if area < min_area:
            continue
        center_y = y + height / 2
        components.append(
            {
                "x": int(x),
                "y": int(y),
                "width": int(width),
                "height": int(height),
                "area": int(area),
                "center_x": int(round(x + width / 2)),
                "center_y": int(round(center_y)),
            }
        )

    if not components:
        return None

    lower_components = [
        component for component in components if component["center_y"] >= image.height * 0.25
    ]
    target_pool = lower_components or components
    core = max(
        target_pool,
        key=lambda component: (
            component["area"],
            min(component["width"], component["height"]),
        ),
    )
    return {key: int(value) for key, value in core.items()}


def detect_alpha_core(image_path: Path) -> dict[str, int] | None:
    image = Image.open(image_path).convert("RGBA")
    alpha = np.array(image)[:, :, 3]
    mask = alpha > 10
    if not np.any(mask):
        return None

    ys, xs = np.where(mask)
    x1 = int(xs.min())
    y1 = int(ys.min())
    x2 = int(xs.max()) + 1
    y2 = int(ys.max()) + 1
    width = x2 - x1
    height = y2 - y1
    return {
        "x": x1,
        "y": y1,
        "width": width,
        "height": height,
        "area": int(mask.sum()),
        "center_x": x1 + width // 2,
        "center_y": y1 + height // 2,
    }


def detect_part_core(image_path: Path, role: str) -> dict[str, int] | None:
    if role in {"left_eye", "right_eye"}:
        return detect_eye_core(image_path)
    return detect_alpha_core(image_path)


def add_part_normalization_metadata(
    manifest: dict[str, Any],
    output_dir: Path,
) -> None:
    default_expression = f"{manifest['personality']}Happy"
    reference_expression = (
        default_expression
        if default_expression in manifest["parts"]
        else manifest["personality"]
        if manifest["personality"] in manifest["parts"]
        else next(iter(manifest["parts"]), None)
    )
    if not reference_expression:
        return

    for role in PART_ROLES:
        part_items: list[tuple[str, dict[str, Any], dict[str, int]]] = []
        for expression_name, expression_data in manifest["parts"].items():
            part_data = expression_data.get("parts", {}).get(role)
            if not part_data:
                continue
            core = detect_part_core(output_dir / part_data["file"], role)
            if not core:
                continue
            if role in {"left_eye", "right_eye"}:
                part_data["eyeCore"] = core
            part_data["partCore"] = core
            part_items.append((expression_name, part_data, core))

        if not part_items:
            continue

        reference_item = next(
            (
                item
                for item in part_items
                if item[0] == reference_expression
            ),
            part_items[0],
        )
        reference_core = reference_item[2]
        reference_part = reference_item[1]
        reference_diameter = (
            reference_core["width"] + reference_core["height"]
        ) / 2
        reference_bbox = reference_part["bbox"]
        reference_ratio_x = reference_core["width"] / max(reference_bbox["width"], 1)
        reference_ratio_y = reference_core["height"] / max(reference_bbox["height"], 1)

        for expression_name, part_data, core in part_items:
            core_diameter = (core["width"] + core["height"]) / 2
            scale = reference_diameter / max(core_diameter, 1)
            bbox = part_data["bbox"]
            current_ratio_x = core["width"] / max(bbox["width"], 1)
            current_ratio_y = core["height"] / max(bbox["height"], 1)
            scale_x = reference_ratio_x / max(current_ratio_x, 0.0001)
            scale_y = reference_ratio_y / max(current_ratio_y, 0.0001)
            part_data["normalization"] = {
                "basis": "eyeCore" if role in {"left_eye", "right_eye"} else "partCore",
                "referenceExpression": reference_item[0],
                "role": role,
                "referenceCore": {
                    "width": reference_core["width"],
                    "height": reference_core["height"],
                    "diameter": round(reference_diameter, 2),
                    "sourceRatio": {
                        "x": round(reference_ratio_x, 4),
                        "y": round(reference_ratio_y, 4),
                    },
                },
                "coreDiameter": round(core_diameter, 2),
                "scale": round(scale, 4),
                "scaleX": round(scale_x, 4),
                "scaleY": round(scale_y, 4),
                "normalizedSize": {
                    "width": int(round(bbox["width"] * scale_x)),
                    "height": int(round(bbox["height"] * scale_y)),
                },
                "apply": {
                    "anchor": "partCoreCenter",
                    "scaleMultiplier": round(scale, 4),
                    "scaleX": round(scale_x, 4),
                    "scaleY": round(scale_y, 4),
                    "coreCenter": {
                        "x": core["center_x"],
                        "y": core["center_y"],
                    },
                },
            }


def write_face_sidecar_manifests(manifest: dict[str, Any], output_dir: Path) -> None:
    for expression_name, expression_data in manifest["parts"].items():
        if "parts" not in expression_data:
            continue

        face_manifest_name = f"{expression_name}.face.json"
        expression_data["face_manifest"] = face_manifest_name
        face_manifest = _build_part_metadata(expression_data["parts"])
        (output_dir / face_manifest_name).write_text(
            json.dumps(face_manifest, ensure_ascii=False, indent=2),
            encoding="utf-8",
        )


def _build_part_metadata(parts: dict[str, Any]) -> dict[str, Any]:
    metadata: dict[str, Any] = {}
    for role in PART_ROLES:
        part = parts[role]
        bbox = part["bbox"]
        width = float(bbox["width"])
        height = float(bbox["height"])
        core = part.get("eyeCore") if role in {"left_eye", "right_eye"} else part.get("partCore")
        if core is None:
            core = part["partCore"]

        metadata_key = ROLE_TO_METADATA_KEY[role]
        metadata[metadata_key] = {
            "file": part["file"],
            "role": metadata_key,
            "naturalSize": {
                "width": bbox["width"],
                "height": bbox["height"],
            },
            "anchor": {
                "type": "coreCenter",
                "x": round(core["center_x"] / width, 4),
                "y": round(core["center_y"] / height, 4),
            },
            "core": {
                "x": round(core["x"] / width, 4),
                "y": round(core["y"] / height, 4),
                "width": round(core["width"] / width, 4),
                "height": round(core["height"] / height, 4),
                "centerX": round(core["center_x"] / width, 4),
                "centerY": round(core["center_y"] / height, 4),
            },
            "rotation": 0,
        }
    return metadata


def iter_source_images(personality_dir: Path) -> list[Path]:
    before_dir = personality_dir / "before"
    source_dir = before_dir if before_dir.is_dir() else personality_dir
    return [
        path
        for path in sorted(source_dir.iterdir())
        if path.is_file() and path.suffix.lower() in SUPPORTED_EXTENSIONS
    ]


def process_personality(personality_dir: Path, output_name: str = "after") -> dict[str, Any]:
    after_dir = personality_dir / output_name
    after_dir.mkdir(parents=True, exist_ok=True)

    manifest: dict[str, Any] = {
        "personality": personality_dir.name,
        "source_layout": "before" if (personality_dir / "before").is_dir() else "flat",
        "parts": {},
    }

    image_paths = iter_source_images(personality_dir)

    for image_path in image_paths:
        expression_name = expression_name_for_source(personality_dir.name, image_path.stem)
        try:
            manifest["parts"][expression_name] = process_image(image_path, after_dir, expression_name)
            print(f"[ok] {personality_dir.name}/{image_path.name}")
        except Exception as error:
            manifest["parts"][expression_name] = {
                "source": image_path.name,
                "error": str(error),
            }
            print(f"[warn] {personality_dir.name}/{image_path.name}: {error}")

    add_part_normalization_metadata(manifest, after_dir)
    write_face_sidecar_manifests(manifest, after_dir)

    (after_dir / "manifest.json").write_text(
        json.dumps(manifest, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )
    return manifest


def main() -> None:
    args = parse_args()
    root = args.root
    personality_dirs = [
        path
        for path in sorted(root.iterdir())
        if path.is_dir() and iter_source_images(path)
    ]
    if not personality_dirs:
        raise FileNotFoundError(f"before 폴더를 가진 성격 폴더가 없습니다: {root}")

    root_manifest: dict[str, Any] = {"root": str(root), "personalities": {}}
    for personality_dir in personality_dirs:
        root_manifest["personalities"][personality_dir.name] = process_personality(
            personality_dir,
            output_name=args.output_name,
        )

    (root / "manifest.json").write_text(
        json.dumps(root_manifest, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )


if __name__ == "__main__":
    main()
