from pydantic import Field

from app.shared import AiRequest, ApiModel, Mode, Page


class ExtractionRequest(AiRequest):
    tender_code: str = Field(min_length=1, max_length=30)
    pages: list[Page] = []


class Requirement(ApiModel):
    """Độ dài khớp với cột của bảng requirement bên Spring Boot."""

    name: str = Field(min_length=1, max_length=300)
    condition: str = Field(min_length=1, max_length=1000)
    page: int = Field(gt=0)
    quote: str = Field(min_length=1, max_length=2000)
    severity: str = Field(min_length=1, max_length=50)


class ExtractionOutput(ApiModel):
    """Phần mô hình phải trả."""

    requirements: list[Requirement]


class ExtractionResult(ExtractionOutput):
    mode: Mode
