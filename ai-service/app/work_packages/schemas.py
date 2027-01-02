from datetime import date
from typing import Annotated, ClassVar, Literal

from pydantic import Field

from app.core.labels import Label, Purpose
from app.drafts.schemas import NumberedContext
from app.shared import ApiModel, BidContext, Citation, LossCase, Mode

Step = Literal["READ_REQUIREMENTS", "SEARCH_STORE", "USE_TOOLS", "ASK_IF_MISSING", "PROPOSE_DELEGATION", "DRAFT"]
Tool = Literal[
    "SEARCH_CAPABILITY", "CHECK_EXPIRY", "RANK_CONTRACTS", "FIND_LOSS_CASES", "ASK_DOCUMENT",
    "PROPOSE_TASK", "SEND_MAIL",
]


class AgentSpec(ApiModel):
    """Cấu hình agent của phòng, do công ty đặt."""

    data_label: ClassVar[Label | None] = Label.COMPANY

    department: str = Field(min_length=1, max_length=200)
    name: str = Field(min_length=1, max_length=200)
    description: str = Field(default="", max_length=4000)
    rules: str = Field(default="", max_length=4000)
    actions: list[str] = []
    steps: list[Step] = []
    tools: list[Tool] = []


class TaskSpec(ApiModel):
    """Người giao gõ tay, nên có giá dự thầu thì không gửi gì cả."""

    data_label: ClassVar[Label | None] = Label.FREE_TEXT

    title: str = Field(min_length=1, max_length=200)
    detail: str = Field(min_length=1, max_length=4000)
    action_code: str | None = None


class PreviousWork(ApiModel):
    """Bản đã nộp và ghi chú yêu cầu sửa của người duyệt."""

    content: Annotated[str, Label.COMPANY]
    note: Annotated[str | None, Label.FREE_TEXT] = None


class DepartmentRef(ApiModel):
    """Phòng khác có thể được đề xuất giao việc."""

    data_label: ClassVar[Label | None] = Label.PUBLIC

    code: str
    name: str


class WorkPackageRequest(ApiModel):
    agent: AgentSpec
    task: TaskSpec
    context: BidContext
    loss_cases: list[LossCase] = []
    closing_on: date | None = None
    previous: PreviousWork | None = None
    answers: list[str] = []
    departments: list[DepartmentRef] = []


class ChecklistItem(ApiModel):
    text: str = Field(min_length=1, max_length=500)
    done: bool
    page: int | None = None


class Question(ApiModel):
    question: str = Field(min_length=1, max_length=500)
    page: int | None = None


class Proposal(ApiModel):
    """Việc đề xuất giao sang phòng khác. Chỉ là đề xuất, người giao mới gửi được."""

    department_code: str
    title: str = Field(min_length=1, max_length=200)
    detail: str = Field(min_length=1, max_length=4000)


class WorkPackageResult(ApiModel):
    """content khớp với cột result của bảng task bên Spring Boot."""

    mode: Mode
    content: str = Field(min_length=1, max_length=20_000)
    checklist: list[ChecklistItem] = []
    citations: list[Citation] = []
    missing: list[Question] = []
    proposals: list[Proposal] = []
    notes: list[str] = []


class WorkPrompt(ApiModel):
    """Dữ liệu gửi mô hình."""

    sent_for: ClassVar[Purpose | None] = Purpose.WORK_PACKAGE

    agent: AgentSpec
    task: TaskSpec
    context: NumberedContext
    loss_cases: list[LossCase] = []
    previous: PreviousWork | None = None
    answers: Annotated[list[str], Label.FREE_TEXT] = []
    departments: list[DepartmentRef] = []
    notes: Annotated[list[str], Label.COMPANY] = []


class ModelItem(ApiModel):
    text: str = Field(min_length=1, max_length=500)
    done: bool
    requirement: int | None


class ModelQuestion(ApiModel):
    question: str = Field(min_length=1, max_length=500)
    requirement: int | None


class ModelProposal(ApiModel):
    department_code: str
    title: str = Field(min_length=1, max_length=200)
    detail: str = Field(min_length=1, max_length=4000)


class WorkOutput(ApiModel):
    """Phần mô hình điền. Mô hình chỉ vào yêu cầu bằng số, không chép lại câu trích."""

    content: str = Field(min_length=1, max_length=20_000)
    checklist: list[ModelItem]
    used_requirements: list[int]
    missing: list[ModelQuestion]
    proposals: list[ModelProposal]