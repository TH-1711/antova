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


class RiskResult(RiskOutput):
    mode: Mode
