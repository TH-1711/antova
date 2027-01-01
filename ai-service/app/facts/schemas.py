from typing import Annotated, ClassVar, Literal

from pydantic import Field

from app.core.labels import Label, Purpose
from app.shared import ApiModel, Mode, Page

# Mã chỉ số của kho năng lực, trùng app/rules/fields.yaml và METRICS ở frontend/src/lib/capabilities.ts.
FactField = Literal[
    "finance.avg_revenue", "finance.net_worth", "contract.similar_value", "contract.similar_count",
    "personnel.key_count",
]


class FactsRequest(ApiModel):
    """Chữ theo trang của một giấy tờ công ty, như POST /v1/documents/pages trả ra."""

    sent_for: ClassVar[Purpose | None] = Purpose.READ_COMPANY

    # A page is public unless said otherwise. These come from the company.
    pages: Annotated[list[Page], Label.COMPANY] = Field(min_length=1, max_length=300)


class FoundFact(ApiModel):
    """Một con số mô hình nói là thấy trong giấy tờ. Đơn vị do mã quyết theo field."""

    field: FactField
    name: str = Field(min_length=1, max_length=200)
    value: float
    page: int = Field(gt=0)
    quote: str = Field(min_length=1, max_length=2000)


class FactsOutput(ApiModel):
    facts: list[FoundFact]


class ProposedFact(ApiModel):
    field: FactField
    name: str
    value: int
    unit: str
    page: int
    quote: str
    # Đọc từ bản scan thì người dùng phải nhìn lại con số.
    scanned: bool = False


class FactsResult(ApiModel):
    mode: Mode
    facts: list[ProposedFact]
    # Số đề xuất bị loại vì câu trích hoặc con số không khớp giấy tờ.
    dropped: int = 0
