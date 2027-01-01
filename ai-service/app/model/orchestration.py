"""What the orchestrator reads and decides. It is an agent: a model plans and sums up, code checks and carries out."""

from typing import Annotated, ClassVar

from pydantic import Field

from app.core.labels import Label, Purpose
from app.shared import ApiModel

MAX_BRIEF = 300


class PlannedRequirement(ApiModel):
    """status is the verdict of the scorer when the bid was scored, else None."""

    name: Annotated[str, Label.PUBLIC]
    status: Annotated[str | None, Label.COMPANY] = None


class PlannedAgent(ApiModel):
    """One department as the orchestrator sees it: what it would have to answer, and how much data it has."""

    data_label: ClassVar[Label | None] = Label.COMPANY

    agent: str
    section: str
    requirements: list[PlannedRequirement]
    facts: dict[str, int]


class PlanTask(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.PLAN

    agents: list[PlannedAgent]


class Assignment(ApiModel):
    """brief is how this department should write, in the words of the orchestrator. Empty: nothing special."""

    agent: str
    brief: str = ""


class Skip(ApiModel):
    """requirements: how many requirements of this department stay unwritten in this run. Above zero only when
    the orchestrator chose to leave the department out."""

    agent: str
    reason: str = ""
    requirements: int = 0


class PlanOutput(ApiModel):
    """What the model returns. Code decides what of it is carried out, see checked_plan."""

    assign: list[Assignment] = []
    skip: list[Skip] = []


class Plan(ApiModel):
    """fallback: the orchestrator could not plan, and the work was given out by the groups of the requirements."""

    assigned: list[Assignment]
    skipped: list[Skip]
    fallback: bool = False


class AgentStanding(ApiModel):
    data_label: ClassVar[Label | None] = Label.COMPANY

    agent: str
    section: str
    status: str
    interaction: str
    questions: int
    blockers: int
    consults: list[str] = []
    error: str | None = None


class SummaryTask(ApiModel):
    """Where every department stands when all of them have stopped. The counts are given, so a summary can
    name them without counting."""

    data_label: ClassVar[Label | None] = Label.COMPANY
    sent_for: ClassVar[Purpose | None] = Purpose.SUMMARIZE

    waiting_decision: int
    waiting_answer: int
    done: int
    failed: int
    # Requirements of departments the orchestrator left out of this run.
    left_out: int = 0
    agents: list[AgentStanding]


class SummaryOutput(ApiModel):
    text: str = Field(default="", max_length=800)
    next_steps: list[str] = Field(default=[], max_length=5)


class Summary(ApiModel):
    """fallback: the orchestrator could not sum up, and the text was built from the state of the run."""

    text: str
    next_steps: list[str]
    fallback: bool = False
