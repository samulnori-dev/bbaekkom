from pydantic import BaseModel, ConfigDict, Field


class BoundingBox(BaseModel):
    x: int
    y: int
    width: int
    height: int


class CandidateImage(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    content_type: str = Field(alias="contentType")
    encoding: str
    base64: str


class ObjectCandidate(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    object_name: str = Field(alias="objectName")
    confidence: float
    bounding_box: BoundingBox = Field(alias="boundingBox")
    original_bounding_box: BoundingBox = Field(alias="originalBoundingBox")
    cutout_image: CandidateImage = Field(alias="cutoutImage")
    mask_image: CandidateImage | None = Field(default=None, alias="maskImage")


class ObjectCandidateExtractionData(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    image_width: int = Field(alias="imageWidth")
    image_height: int = Field(alias="imageHeight")
    original_image_width: int = Field(alias="originalImageWidth")
    original_image_height: int = Field(alias="originalImageHeight")
    model: str
    candidates: list[ObjectCandidate]


class ObjectCandidateExtractionResponse(BaseModel):
    status: int
    message: str
    data: ObjectCandidateExtractionData
