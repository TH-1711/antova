from typing import Annotated, ClassVar, Literal

from pydantic import Field

from app.core.labels import Label, Purpose
from app.shared import ApiModel, BidContext, LossCase, Mode


class DraftText(ApiModel):
    kind: Annotated[str, Label.COMPANY]
    content: Annotated[str, Label.COMPANY]


class RiskRequest(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.SCAN_RISKS

    context: BidContext
    drafts: list[DraftText] = []
    loss_cases: list[LossCase] = Field(min_length=1)


class Warning(ApiModel):
    """Độ dài khớp với cột của bảng risk_warning bên Spring Boot."""

    title: str = Field(min_length=1, max_length=300)
    detail: str = Field(min_length=1, max_length=2000)
    severity: Literal["HIGH", "MEDIUM", "LOW"]
    loss_case_id: str
    page: int = Field(gt=0)
    quote: str = Field(min_length=1, max_length=2000)


class RiskOutput(ApiModel):
    warnings: list[Warning]


# What code verified about a warning. Everything else in it is the model's judgement.
Check = Literal["LOSS_CASE_EXISTS", "QUOTE_IN_REQUIREMENT"]


class CitedRequirement(ApiModel):
    name: str
    condition: str
    page: int
    quote: str


class WarningExplanation(ApiModel):
    """Where a warning comes from, built by code from the request. The model never writes it.

    requirement is None when the quote matches the text of a requirement that cannot be told apart.
    same_category says whether the old case was lost in a tender of the same category as this one.
    """

    loss_case: LossCase
    requirement: CitedRequirement | None
    same_category: bool
    checks: list[Check]


class ExplainedWarning(Warning):
    explanation: WarningExplanation | None = None


class RiskResult(ApiModel):
    mode: Mode
    warnings: list[ExplainedWarning]
