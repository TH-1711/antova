from pydantic import Field

from app.requirements.criteria import Bidder, Group, Metric, Op, Unit
from app.shared import ApiModel, Citation, Mode, Page


class ExtractionRequest(ApiModel):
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


class ExtractedRequirement(Requirement):
    """Phần thêm cho bộ chấm. Chỉ có mặt khi HSMT dài, được đọc theo từng phần."""

    group: Group | None = None
    metric: Metric | None = None
    op: Op | None = None
    value: float | None = None
    unit: Unit | None = None
    applies_to: list[Bidder] = []
    documents: list[str] = []
    sources: list[Citation] = []


class Unproven(ApiModel):
    """Yêu cầu có câu trích không tìm thấy ở trang đã ghi, hoặc lấy từ trang scan. Không lưu như yêu cầu thật."""

    name: str
    page: int
    quote: str
    reason: str


class ExtractionResult(ApiModel):
    mode: Mode
    requirements: list[ExtractedRequirement]
    needs_review: list[Unproven] = []
    # Kinds of requirement that nearly every tender has and that no part of this one gave. Only for a long HSMT.
    # "Not found in what was read", never "the tender has none": a person looks before relying on it.
    not_found: list[Metric] = []
