"""Kiểu dùng chung giữa các tính năng. Tên trường JSON khớp với DTO mà backend gửi sang."""

from datetime import date
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

Mode = Literal["MOCK", "API"]
DraftKind = Literal["COVER_LETTER", "CAPABILITY", "TECHNICAL", "PERSONNEL"]
IssueLevel = Literal["BLOCKER", "SUGGESTION"]


class ApiModel(BaseModel):
    """JSON dùng camelCase để khớp với backend, Python vẫn dùng snake_case."""

    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class Page(ApiModel):
    """Một trang HSMT dạng chữ."""

    page: int = Field(gt=0)
    text: str
    # Left out of the JSON when false, so older messages and prompts stay the same.
    scanned: bool = Field(default=False, exclude_if=lambda scanned: not scanned)


class Citation(ApiModel):
    page: int = Field(gt=0)
    quote: str = Field(min_length=1, max_length=2000)


class Tender(ApiModel):
    code: str
    name: str
    investor: str
    category: str


class SourcedRequirement(ApiModel):
    """Yêu cầu đã trích ở lần chạy trước, kèm căn cứ."""

    name: str
    condition: str
    page: int = Field(gt=0)
    quote: str


class Capability(ApiModel):
    kind: str
    name: str
    detail: str = ""
    amount: int | None = None
    expires_on: date | None = None


class LossCase(ApiModel):
    """Ca trượt thầu đã ghi lại, kèm lý do."""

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
