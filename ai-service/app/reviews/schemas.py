from typing import Annotated, ClassVar, Literal

from pydantic import Field

from app.core.labels import Label, Purpose
from app.shared import ApiModel, BidContext, Citation, DraftKind, IssueLevel, LossCase, Mode

MAX_TEXT = 1000


class ReviewLossCase(LossCase):
    """has_source: ca có văn bản làm căn cứ. Không có thì chỉ được dùng để gợi ý."""

    has_source: bool = False


class ReviewedDraft(ApiModel):
    content: str = Field(min_length=1)
    citations: list[Citation] = []


class ReviewRequest(ApiModel):
    kind: DraftKind
    context: BidContext
    draft: ReviewedDraft
    loss_cases: list[ReviewLossCase] = []


class ReviewTask(ApiModel):
    """Dữ liệu gửi mô hình. Không gửi lại câu trích, vì code đã đối chiếu xong."""

    sent_for: ClassVar[Purpose | None] = Purpose.REVIEW

    kind: DraftKind
    context: BidContext
    draft: Annotated[str, Label.COMPANY]
    loss_cases: list[ReviewLossCase]


class Finding(ApiModel):
    """Một điểm yếu. page là trang của yêu cầu liên quan, loss_case_id là ca trượt tương tự, nếu có."""

    level: IssueLevel
    text: str = Field(min_length=1, max_length=MAX_TEXT)
    page: int | None = Field(default=None, gt=0)
    loss_case_id: str | None = None


class ReviewOutput(ApiModel):
    issues: list[Finding]


class Issue(Finding):
    source: Literal["CODE", "REVIEWER"]


class ReviewResult(ApiModel):
    mode: Mode
    issues: list[Issue]
