from enum import StrEnum
from typing import Annotated, ClassVar, Literal

from pydantic import Field

from app.core.labels import Label, Purpose
from app.shared import ApiModel, BidContext, Citation, DraftKind, IssueLevel, LossCase, Mode

MAX_TEXT = 1000


class LossCause(StrEnum):
    """Vì sao trượt, khớp enum LossCause của backend."""

    LACK_CAPACITY = "LACK_CAPACITY"
    MISSING_DOCUMENT = "MISSING_DOCUMENT"
    NOT_PROVEN = "NOT_PROVEN"
    PRICE = "PRICE"
    UNKNOWN = "UNKNOWN"


# Ca liên quan vì cùng chỉ số, cùng nhóm yêu cầu, hay mới chỉ so được bằng chữ.
MatchedBy = Literal["METRIC", "GROUP", "TEXT"]


class ReviewLossCase(LossCase):
    """has_source: ca có văn bản làm căn cứ. cause và matched_by trống khi bên gọi không nói."""

    has_source: bool = False
    cause: LossCause | None = None
    matched_by: MatchedBy | None = None

    @property
    def may_block(self) -> bool:
        """Chỉ ca có căn cứ, đúng chỉ số, và là lỗi mà viết lại thì sửa được mới được buộc sửa bản nháp."""
        fixable = self.cause in (None, LossCause.NOT_PROVEN)
        return self.has_source and fixable and self.matched_by in (None, "METRIC")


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


class CaseReviewTask(ApiModel):
    """Chỉ hỏi bản nháp có lặp lại lỗi của ca trượt cũ không, tách khỏi lượt soi chung."""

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
