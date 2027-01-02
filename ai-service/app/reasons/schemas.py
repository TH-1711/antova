from typing import Annotated, ClassVar, Literal

from pydantic import Field

from app.core.labels import Label, Purpose
from app.shared import ApiModel, Mode

# CATEGORY, PROVINCE, INVESTOR, PRICE_LOW and PRICE_HIGH move the ranking. The others are only kept:
# CAPABILITY is something the company lacks, TEMPORARY will pass, OTHER fits nowhere.
Topic = Literal["CATEGORY", "PROVINCE", "INVESTOR", "PRICE_LOW", "PRICE_HIGH", "CAPABILITY", "TEMPORARY", "OTHER"]


class ReasonTender(ApiModel):
    """Public facts of the tender, so the model knows what "here" or "this investor" means."""

    data_label: ClassVar[Label | None] = Label.PUBLIC

    name: str
    investor: str
    category: str
    province: str


class ReasonRequest(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.READ_REASON

    # Not FREE_TEXT: a price here is hidden, not refused. The decision is saved already, nobody waits to retype it.
    reason: Annotated[str, Label.COMPANY] = Field(min_length=1, max_length=1000)
    tender: ReasonTender


class ReasonSignal(ApiModel):
    """quote fits the column of decision_signal in the backend."""

    topic: Topic
    quote: str = Field(min_length=1, max_length=1000)


class ReasonOutput(ApiModel):
    signals: list[ReasonSignal] = Field(max_length=8)


class ReasonResult(ApiModel):
    mode: Mode
    signals: list[ReasonSignal]
