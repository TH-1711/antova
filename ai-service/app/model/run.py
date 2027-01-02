"""Data of an agent run: what the API takes and returns, and what one task remembers between steps."""

from datetime import UTC, datetime
from enum import StrEnum
from typing import Annotated, Any, Literal, Self
from uuid import UUID

from pydantic import AwareDatetime, BaseModel, Field, JsonValue, computed_field, model_validator

from app.core.labels import Label
from app.core.text import text, without_hidden
from app.drafts.schemas import MissingInfo
from app.model.problem import Problem, ProblemCode
from app.model.score import ScoreRequest
from app.requirements.criteria import Group
from app.model.orchestration import Plan, Summary
from app.reviews.schemas import ReviewLossCase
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


class Interaction(StrEnum):
    """What a task needs from the user right now. The interface draws from this, whichever agent it is."""

    NONE = "NONE"
    ANSWER = "ANSWER"
    DECISION = "DECISION"


class Step(StrEnum):
    """Where a working agent is."""

    COLLECT = "COLLECT"
    WRITE = "WRITE"
    CHECK = "CHECK"
    REVIEW = "REVIEW"


class ConsultStatus(StrEnum):
    """ANSWERED: the colleague had the data. NO_DATA: it had none. FAILED: it could not be asked.
    TO_USER: the orchestrator sent the question to the user without asking a colleague."""

    ANSWERED = "ANSWERED"
    NO_DATA = "NO_DATA"
    FAILED = "FAILED"
    TO_USER = "TO_USER"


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


# After these a task can be run again as it is. The others need something no reply can give.
RETRYABLE = (FailureCode.MODEL_TIMEOUT, FailureCode.MODEL_ERROR, FailureCode.INTERNAL_ERROR)
# The run shows the highest need among its tasks.
_NEEDS = [Interaction.NONE, Interaction.ANSWER, Interaction.DECISION]


def offered(
    status: TaskStatus, has_questions: bool, error: FailureCode | None, price_in_draft: bool,
) -> tuple[Interaction, list[ReplyAction]]:
    """What the task waits for, and the replies it takes now. Code reads the saved state, no model fills this.

    Every action listed is one the reply rules accept. A bid that closed may still be retried once the backend
    sends a later closing time: that is not offered here, because this view cannot know the time changed.
    """
    if status == TaskStatus.WAITING_USER:
        if has_questions:
            return Interaction.ANSWER, [ReplyAction.ANSWER, ReplyAction.RETURN]
        # A draft that shows the bid price is never approved.
        approve = [] if price_in_draft else [ReplyAction.APPROVE]
        return Interaction.DECISION, [*approve, ReplyAction.RETURN]
    if status == TaskStatus.FAILED and error in RETRYABLE:
        return Interaction.DECISION, [ReplyAction.RETRY]
    return Interaction.NONE, []


class RunError(Exception):
    """A request that cannot be served in the current state."""

    def __init__(self, code: RunErrorCode, problems: list[Problem] | None = None) -> None:
        super().__init__(code)
        self.code = code
        self.problems = problems or []


class RunRequirement(SourcedRequirement):
    """The group decides which agent gets this requirement. id ties it to its line of the scoring input."""

    group: Group
    id: str | None = Field(default=None, max_length=100)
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


class MatchedCase(ReviewLossCase):
    """An old lost bid. requirement_ids are the requirements of this bid that the backend matched it to."""

    requirement_ids: list[str] = []


class Lesson(ApiModel):
    """What a writer should do this time. The old bid, its reason and its figures stay out, so they cannot end up in
    a draft. requirements are the numbers the writer sees. DOCUMENT: the lesson is about a paper to ask the user for,
    because no wording makes up for a paper that is missing."""

    kind: Literal["WRITE", "DOCUMENT"] = "WRITE"
    requirements: Annotated[list[int], Label.PUBLIC]
    avoid: Annotated[str, Label.COMPANY]


class Work(CleanInput):
    """What the company hands to its agents. notes are standing wishes about wording and priorities."""

    tender: Tender
    requirements: list[RunRequirement] = Field(min_length=1)
    facts: list[Capability]
    notes: list[Note] = Field(default=[], max_length=10)
    # What the backend sends to /v1/score, for the whole bid. Agents then read the verdict on their own part.
    score: ScoreRequest | None = None
    # Old lost bids the company may see. They are lessons, never a source for a draft, see app/agents/lessons.py.
    loss_cases: list[MatchedCase] = []


class StartRun(Work):
    """run_id: the backend may choose the id, so asking twice for the same run opens it once."""

    company_id: UUID
    run_id: UUID | None = None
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
    # The scoring input as it is now. A run may wait for hours, and the company may add a figure meanwhile.
    score: ScoreRequest | None = None

    @model_validator(mode="after")
    def need_text(self) -> Self:
        if self.action in (ReplyAction.RETURN, ReplyAction.ANSWER) and not self.text.strip():
            raise ValueError("text is required for RETURN and ANSWER")
        return self


class Consult(ApiModel):
    """One question of this agent about data of another department: where it went and how it ended.

    to is an agent, or "user" when the orchestrator sent the question there. reason is why the orchestrator sent
    it there, empty when the table of owners decided.
    """

    to: str
    kind: str
    question: str
    status: ConsultStatus
    answer: str = ""
    reason: str = ""


class TaskState(BaseModel):
    """Saved after every step. Only plain JSON goes into the saved copy."""

    agent: str
    context: BidContext
    # One for each requirement of the context, in the same order. None where the backend sent no id.
    requirement_ids: list[str | None] = []
    score: ScoreRequest | None = None
    # The few lost bids closest to this agent's requirements, for its reviewer, and what its writer learns from them.
    # Both are empty in work saved before these fields existed.
    loss_cases: list[MatchedCase] = []
    lessons: list[Lesson] = []
    notes: list[str] = []
    note: str | None = None
    input_problems: list[Problem] = []
    tool_results: dict[str, JsonValue] = {}
    content: str | None = None
    citations: list[Citation] = []
    questions: list[MissingInfo] = []
    answers: list[Answered] = []
    problems: list[Problem] = []
    # Data of other departments, by kind. Never shown to this agent: it goes with a question to its owner.
    peer_facts: dict[str, list[Capability]] = {}
    # What the writer lacks that a colleague owns, until the colleagues were asked.
    needs: list[MissingInfo] = []
    consults: list[Consult] = []
    # A colleague answered, so the draft is written once more with the answer.
    rewrite: bool = False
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
    consults: list[Consult] = []
    error: FailureCode | None = None
    # Only while the agent works.
    step: Step | None = None

    @computed_field
    @property
    def error_text(self) -> str | None:
        return text(self.error) if self.error else None

    @computed_field
    @property
    def interaction(self) -> Interaction:
        return self._offered()[0]

    @computed_field
    @property
    def actions(self) -> list[ReplyAction]:
        return self._offered()[1]

    def _offered(self) -> tuple[Interaction, list[ReplyAction]]:
        price = any(p.level == "BLOCKER" and p.code == ProblemCode.BID_PRICE_FOUND for p in self.problems)
        return offered(self.status, bool(self.questions), self.error, price)


class RunView(ApiModel):
    """busy: at least one agent is still working, so ask again."""

    id: UUID
    bid_id: UUID
    mode: Mode
    busy: bool
    tasks: list[TaskView]
    # Both from the orchestrator agent. None when a run has none, or before its agents stopped the first time.
    plan: Plan | None = None
    summary: Summary | None = None

    @computed_field
    @property
    def interaction(self) -> Interaction:
        return max((task.interaction for task in self.tasks), key=_NEEDS.index, default=Interaction.NONE)
