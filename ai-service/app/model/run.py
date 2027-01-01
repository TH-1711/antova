"""Data of an agent run: what the API takes and returns, and what one task remembers between steps."""

from datetime import UTC, datetime
from enum import StrEnum
from typing import Annotated, Any, Self
from uuid import UUID

from pydantic import AwareDatetime, BaseModel, Field, JsonValue, computed_field, model_validator

from app.core.labels import Label
from app.core.text import text, without_hidden
from app.drafts.schemas import MissingInfo
from app.model.problem import Problem
from app.requirements.criteria import Group
from app.shared import ApiModel, BidContext, Capability, Citation, DraftKind, Mode, SourcedRequirement, Tender

Note = Annotated[str, Field(min_length=1, max_length=300)]
# Python cannot read every date Postgres can store, and one unreadable row would stop the service from starting.
ClosingTime = Annotated[AwareDatetime, Field(gt=datetime(2000, 1, 1, tzinfo=UTC), lt=datetime(2100, 1, 1, tzinfo=UTC))]


class TaskStatus(StrEnum):
    RUNNING = "RUNNING"
    WAITING_USER = "WAITING_USER"
    DONE = "DONE"
    FAILED = "FAILED"


class ReplyAction(StrEnum):
    APPROVE = "APPROVE"
    RETURN = "RETURN"
    ANSWER = "ANSWER"
    RETRY = "RETRY"


class RunErrorCode(StrEnum):
    RUN_NOT_FOUND = "RUN_NOT_FOUND"
    AGENT_NOT_FOUND = "AGENT_NOT_FOUND"
    ALREADY_RUNNING = "ALREADY_RUNNING"
    WRONG_STATE = "WRONG_STATE"
    MODE_CHANGED = "MODE_CHANGED"
    DRAFT_CHANGED = "DRAFT_CHANGED"
    QUESTIONS_OPEN = "QUESTIONS_OPEN"
    NO_QUESTIONS = "NO_QUESTIONS"
    BID_PRICE_IN_DRAFT = "BID_PRICE_IN_DRAFT"
    PROBLEMS_NOT_ACCEPTED = "PROBLEMS_NOT_ACCEPTED"
    INPUT_REJECTED = "INPUT_REJECTED"
    DATABASE_REQUIRED = "DATABASE_REQUIRED"
    WORK_LOST = "WORK_LOST"
    BID_CLOSED = "BID_CLOSED"


class FailureCode(StrEnum):
    """Why a task stopped on its own."""

    MODEL_TIMEOUT = "MODEL_TIMEOUT"
    MODEL_ERROR = "MODEL_ERROR"
    MODE_CHANGED = "MODE_CHANGED"
    INTERNAL_ERROR = "INTERNAL_ERROR"
    WORK_LOST = "WORK_LOST"
    BID_CLOSED = "BID_CLOSED"


class RunError(Exception):
    """A request that cannot be served in the current state."""

    def __init__(self, code: RunErrorCode, problems: list[Problem] | None = None) -> None:
        super().__init__(code)
        self.code = code
        self.problems = problems or []


class RunRequirement(SourcedRequirement):
    """The group decides which agent gets this requirement."""

    group: Group
    # Same limits as Citation: the quote is cited as it is, so a wrong one must fail here and not after paid work.
    quote: str = Field(min_length=1, max_length=2000)


class CleanInput(ApiModel):
    """Cleaned before any check, so hidden characters cannot split a word the guardrail looks for."""

    @model_validator(mode="before")
    @classmethod
    def clean(cls, data: Any) -> Any:
        return without_hidden(data)


class Answered(ApiModel):
    """What the user was asked and what they said, so a short answer such as "7" keeps its meaning."""

    questions: Annotated[list[str], Label.COMPANY]
    answer: Annotated[str, Label.FREE_TEXT]


class Work(CleanInput):
    """What the company hands to its agents. notes are standing wishes about wording and priorities."""

    tender: Tender
    requirements: list[RunRequirement] = Field(min_length=1)
    facts: list[Capability]
    notes: list[Note] = Field(default=[], max_length=10)


class StartRun(Work):
    company_id: UUID
    bid_id: UUID
    closing_at: ClosingTime
    agents: list[str] = Field(min_length=1)


class UserReply(CleanInput):
    """version is the one the user was looking at, so nobody approves a draft they have not seen.

    accept_problems: the user has read the blockers of this draft and approves it anyway.
    closing_at: the closing time as the backend knows it now. It is kept, because an investor may extend a bid.
    """

    action: ReplyAction
    version: int = Field(gt=0)
    text: str = Field(default="", max_length=2000)
    accept_problems: bool = False
    closing_at: ClosingTime | None = None

    @model_validator(mode="after")
    def need_text(self) -> Self:
        if self.action in (ReplyAction.RETURN, ReplyAction.ANSWER) and not self.text.strip():
            raise ValueError("text is required for RETURN and ANSWER")
        return self


class TaskState(BaseModel):
    """Saved after every step. Only plain JSON goes into the saved copy."""

    agent: str
    context: BidContext
    notes: list[str] = []
    note: str | None = None
    input_problems: list[Problem] = []
    tool_results: dict[str, JsonValue] = {}
    content: str | None = None
    citations: list[Citation] = []
    questions: list[MissingInfo] = []
    answers: list[Answered] = []
    problems: list[Problem] = []
    version: int = 1
    writes: int = 0
    calls: int = 0
    asked: bool = False
    action: ReplyAction | None = None


def problem_text(problem: Problem) -> str:
    return text(problem.code, page=problem.page or "?", detail=problem.detail)


class ProblemView(Problem):
    @computed_field
    @property
    def text(self) -> str:
        return problem_text(self)


class TaskView(ApiModel):
    agent: str
    section: DraftKind
    status: TaskStatus
    version: int
    draft: str | None = None
    citations: list[Citation] = []
    problems: list[ProblemView] = []
    questions: list[MissingInfo] = []
    error: FailureCode | None = None

    @computed_field
    @property
    def error_text(self) -> str | None:
        return text(self.error) if self.error else None


class RunView(ApiModel):
    """busy: at least one agent is still working, so ask again."""

    id: UUID
    bid_id: UUID
    mode: Mode
    busy: bool
    tasks: list[TaskView]
