from typing import Annotated, ClassVar, Literal

from pydantic import Field

from app.core.labels import Label, Purpose
from app.shared import (
    ApiModel,
    BidContext,
    Citation,
    DraftKind,
    IssueLevel,
    LossCase,
    Mode,
    SourcedRequirement,
)

CapabilityKind = Literal["PRODUCT", "PERSONNEL", "FINANCE", "CONTRACT", "DOCUMENT"]


class PreviousIssue(ApiModel):
    level: IssueLevel
    text: Annotated[str, Label.COMPANY]


class PreviousDraft(ApiModel):
    """Bản trước cần sửa: lỗi do bước soi nêu và ghi chú của người duyệt."""

    content: Annotated[str, Label.COMPANY]
    issues: list[PreviousIssue] = []
    note: Annotated[str | None, Label.FREE_TEXT] = None


class Brief(ApiModel):
    """Lời giao việc cho agent soạn. preferences là dặn dò của công ty, chỉ đổi cách viết và thứ tự ưu tiên."""

    preferences: Annotated[list[str], Label.FREE_TEXT] = []
    can_ask: bool = False
    previous: PreviousDraft | None = None


class DraftSubject(ApiModel):
    """loss_cases là bài học để tránh lặp lỗi, không bao giờ là căn cứ."""

    sent_for: ClassVar[Purpose | None] = Purpose.DRAFT

    kind: DraftKind
    context: BidContext
    loss_cases: list[LossCase] = Field(default=[], exclude_if=lambda cases: not cases)


class DraftRequest(DraftSubject):
    brief: Brief | None = None


class NumberedRequirement(SourcedRequirement):
    number: int


class NumberedContext(BidContext):
    requirements: list[NumberedRequirement]


class AgentTask(ApiModel):
    """Dữ liệu gửi mô hình khi có brief. Yêu cầu được đánh số để mô hình không phải chép lại câu trích."""

    sent_for: ClassVar[Purpose | None] = Purpose.DRAFT

    kind: DraftKind
    context: NumberedContext
    brief: Brief


class DraftOutput(ApiModel):
    """Độ dài khớp với cột của bảng draft bên Spring Boot."""

    content: str = Field(min_length=1, max_length=20_000)
    citations: list[Citation] = Field(min_length=1)


class MissingInfo(ApiModel):
    """Một câu hỏi cho người dùng. page là trang của yêu cầu đang thiếu dữ liệu."""

    capability_kind: CapabilityKind
    question: str = Field(min_length=1, max_length=500)
    page: int | None = Field(default=None, gt=0)


class AgentOutput(ApiModel):
    content: str = Field(min_length=1, max_length=20_000)
    used_requirements: list[int]


class AskingOutput(AgentOutput):
    missing: list[MissingInfo]


class DraftResult(ApiModel):
    """missing chỉ có mặt khi request có brief."""

    mode: Mode
    content: str = Field(min_length=1, max_length=20_000)
    citations: list[Citation]
    missing: list[MissingInfo] = []
