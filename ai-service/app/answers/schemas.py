from typing import Annotated, ClassVar
from uuid import UUID

from pydantic import Field, field_validator

from app.core.labels import Label, Purpose
from app.embedding.trace import Explanation
from app.shared import ApiModel, BidContext, Citation, LossCase, Mode, Page


class AnswerRequest(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.ANSWER

    question: Annotated[str, Label.FREE_TEXT] = Field(min_length=1, max_length=1000)
    context: BidContext
    pages: list[Page] = []
    # Sent by a backend that knows the index. With both, the clauses of the tender are kept between questions.
    # Never part of what a model reads.
    company_id: UUID | None = Field(default=None, exclude=True)
    tender_id: UUID | None = Field(default=None, exclude=True)
    # Old lost bids the company may see. Read only for a question about experience, by the clause search.
    loss_cases: list[LossCase] = Field(default=[], exclude_if=lambda cases: not cases)


class AnswerOutput(ApiModel):
    """found là false khi hồ sơ không có câu trả lời, khi đó không cần căn cứ."""

    found: bool
    answer: str = Field(min_length=1, max_length=8000)
    citations: list[Citation]


class ClauseAnswerOutput(AnswerOutput):
    """What the model fills in for the clause search. case_ids are the old cases its answer rests on."""

    case_ids: list[str] = []

    @field_validator("case_ids", mode="before")
    @classmethod
    def _none_is_empty(cls, value: object) -> object:
        # A model told to write null for a field without a value does so here when no case was sent.
        return [] if value is None else value


class AnswerResult(AnswerOutput):
    mode: Mode
    # Only set by the clause search. Built by code from what was read, not written by the model.
    explanation: Explanation | None = None
    # The old cases the answer rests on, so the backend can accept an answer that quotes no page of the tender.
    case_ids: list[str] = Field(default=[], exclude_if=lambda ids: not ids)
