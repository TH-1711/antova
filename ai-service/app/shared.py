"""Kiểu dùng chung giữa các tính năng. Tên trường JSON khớp với DTO mà backend gửi sang."""

from datetime import date
from typing import Annotated, ClassVar, Literal

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

from app.core.labels import Label, Purpose

Mode = Literal["MOCK", "API"]
DraftKind = Literal["COVER_LETTER", "CAPABILITY", "TECHNICAL", "PERSONNEL"]
IssueLevel = Literal["BLOCKER", "SUGGESTION"]


class ApiModel(BaseModel):
    """JSON dùng camelCase để khớp với backend, Python vẫn dùng snake_case."""

    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)
    # Kiểu nào gửi cho mô hình thì khai hai dòng này, xem app/core/labels.py.
    data_label: ClassVar[Label | None] = None
    sent_for: ClassVar[Purpose | None] = None


class Page(ApiModel):
    """Một trang HSMT dạng chữ."""

    data_label: ClassVar[Label | None] = Label.PUBLIC

    page: int = Field(gt=0)
    text: str
    # Left out of the JSON when false, so older messages and prompts stay the same.
    scanned: bool = Field(default=False, exclude_if=lambda scanned: not scanned)


class Citation(ApiModel):
    page: int = Field(gt=0)
    quote: str = Field(min_length=1, max_length=2000)


class Tender(ApiModel):
    data_label: ClassVar[Label | None] = Label.PUBLIC

    code: str
    name: str
    investor: str
    category: str


class SourcedRequirement(ApiModel):
    """Yêu cầu đã trích ở lần chạy trước, kèm căn cứ."""

    data_label: ClassVar[Label | None] = Label.PUBLIC

    name: str
    condition: str
    page: int = Field(gt=0)
    quote: str


class Capability(ApiModel):
    """Nhãn đặt ở từng trường, để trường thêm sau này không tự động được gửi đi."""

    kind: Annotated[str, Label.COMPANY]
    name: Annotated[str, Label.COMPANY]
    detail: Annotated[str, Label.COMPANY] = ""
    # Có loại năng lực mà số tiền là bí mật, xem secret_amounts trong app/rules/data_routing.yaml.
    amount: Annotated[int | None, Label.COMPANY] = None
    expires_on: Annotated[date | None, Label.COMPANY] = None


class LossCase(ApiModel):
    """Ca trượt thầu đã ghi lại, kèm lý do."""

    data_label: ClassVar[Label | None] = Label.COMPANY

    id: str
    title: str
    category: str
    reason: str
    lesson: str


class BidContext(ApiModel):
    """Những gì đã biết về một gói đang dự thầu. Khớp với record BidContext của backend."""

    tender: Tender
    requirements: list[SourcedRequirement]
    capabilities: list[Capability]
