"""Scoring one dossier: what the tender asks, what the company files show, and the result.

The values of CheckStatus, Consequence and Conclusion are the ones frontend/src/lib/scores.ts already reads.
"""

from datetime import date
from enum import StrEnum

from pydantic import BaseModel, Field

from app.requirements.criteria import Metric, Op, Unit
from app.shared import ApiModel, Page


class CheckStatus(StrEnum):
    PASSED = "dat"
    FAILED = "khong_dat"
    UNCLEAR = "chua_ro"


class Consequence(StrEnum):
    REJECTED = "gay_loai"
    FIXABLE = "sua_duoc"
    ADD_LATER = "bo_sung_sau"
    READ_AGAIN = "can_doc_lai"


class Conclusion(StrEnum):
    NOT_READY = "chua_nop_duoc"
    INCOMPLETE = "can_bo_sung"
    READY = "san_sang_duyet"


class Reason(StrEnum):
    VALUE_MEETS = "VALUE_MEETS"
    VALUE_FAILS = "VALUE_FAILS"
    TEXT_MEETS = "TEXT_MEETS"
    TEXT_FAILS = "TEXT_FAILS"
    NO_EVIDENCE = "NO_EVIDENCE"
    NOT_PROVEN = "NOT_PROVEN"
    FILES_DISAGREE = "FILES_DISAGREE"
    OTHER_UNIT = "OTHER_UNIT"
    OTHER_START = "OTHER_START"
    BLANK_IN_TENDER = "BLANK_IN_TENDER"
    REQUIREMENT_DOUBTFUL = "REQUIREMENT_DOUBTFUL"
    NOT_COMPARABLE = "NOT_COMPARABLE"
    NO_FACT = "NO_FACT"
    FACT_EXPIRED = "FACT_EXPIRED"
    FACTS_DISAGREE = "FACTS_DISAGREE"
    MISSING_DOCS = "MISSING_DOCS"


class Finding(StrEnum):
    VALUE = "VALUE"
    MEETS = "MEETS"
    FAILS = "FAILS"


class FilePage(Page):
    """Pages of different files share the same numbers, so a page is only known together with its file."""

    file: str


class Condition(ApiModel):
    """One requirement, ready to be scored. problem is set when the requirement itself cannot be trusted."""

    id: str
    name: str
    op: Op | None = None
    value: float | None = None
    unit: Unit | None = None
    documents: list[str] = []
    file: str
    page: int = Field(gt=0)
    quote: str
    consequence: Consequence
    problem: Reason | None = None

    @property
    def measured(self) -> bool:
        return self.op is not None and self.value is not None


class Reading(ApiModel):
    """What the model says it saw in a company file. value is only filled for measured conditions."""

    condition_id: str
    finding: Finding
    value: float | None
    file: str
    page: int = Field(gt=0)
    quote: str = Field(min_length=1, max_length=2000)


class CheckedReading(ApiModel):
    """problem is set when the quote or the number is not really in the file."""

    reading: Reading
    scanned: bool = False
    problem: str | None = None
    counted_from: str | None = None


class CheckResult(ApiModel):
    requirement_id: str
    name: str
    status: CheckStatus
    severity: Consequence | None
    reason_code: Reason
    reason: str
    page: int
    company_value: str | None = None
    sources: list[Reading] = []
    # A person has to look: the answer rests on the model's understanding of words, or on a scan.
    confirm: bool = False


class DossierScore(ApiModel):
    conclusion: Conclusion
    results: list[CheckResult]
    # Company files that name another tender. They are never used as evidence.
    ignored_files: list[str] = []


class Rule(ApiModel):
    """One requirement as a comparison. Without field, op or value it cannot be decided by code."""

    id: str
    field: str | None = None
    op: Op | None = None
    value: float | None = None
    unit: Unit | None = None
    page: int = Field(gt=0)
    consequence: Consequence


class Fact(ApiModel):
    """One capability figure the company has confirmed."""

    field: str = Field(max_length=60)
    value: float | None = None
    unit: str | None = Field(default=None, max_length=20)
    expires_on: date | None = None
    missing_docs: list[str] = []


class RuleResult(BaseModel):
    """The names of the SCORE contract, so no camelCase here."""

    requirement_id: str
    status: CheckStatus
    severity: Consequence | None
    reason: str
    page: int
    missing_docs: list[str] = []


class Evaluation(BaseModel):
    conclusion: Conclusion
    results: list[RuleResult]


class ScoreRequirement(ApiModel):
    """A confirmed requirement as Spring Boot stores it. severity is the label the user sees."""

    id: str
    metric: Metric | None = None
    op: Op | None = None
    value: float | None = None
    unit: Unit | None = None
    page: int = Field(gt=0)
    severity: str


class ScoreRequest(ApiModel):
    dossier_id: str
    requirements: list[ScoreRequirement] = Field(max_length=500)
    facts: list[Fact] = Field(max_length=500)


class ScoreResponse(BaseModel):
    dossier_id: str
    results: list[RuleResult]
    conclusion: Conclusion
