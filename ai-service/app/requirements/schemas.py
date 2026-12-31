from typing import Any, Literal, get_args

from pydantic import Field, field_validator

from app.shared import ApiModel, Mode, Page

# Danh sách đóng. Khớp với RequirementField.java của backend và requirementFields.ts của frontend.
RequirementField = Literal[
    "bid_security.amount",
    "bid_security.days",
    "bid.validity_days",
    "bid.alternative_proposal",
    "doc.business_registration",
    "doc.delivery_schedule",
    "doc.tech_statement",
    "doc.technical_evidence",
    "company.revenue",
    "company.similar_contract_amount",
]
FIELDS: tuple[str, ...] = get_args(RequirementField)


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
    # None là không thuộc loại nào trong danh sách.
    field: RequirementField | None = None

    @field_validator("field", mode="before")
    @classmethod
    def _drop_unknown_field(cls, value: Any) -> Any:
        """Mô hình đặt loại lạ thì để trống cho người dùng chọn, không bỏ cả lần trích."""
        return value if value in FIELDS else None


class ExtractionOutput(ApiModel):
    """Phần mô hình phải trả."""

    requirements: list[Requirement]


class ExtractionResult(ExtractionOutput):
    mode: Mode
