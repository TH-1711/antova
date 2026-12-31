from uuid import UUID

from pydantic import Field

from app.embedding.trace import Explanation
from app.shared import ApiModel, BidContext, Citation, Mode, Page


class AnswerRequest(ApiModel):
    question: str = Field(min_length=1, max_length=1000)
    context: BidContext
    pages: list[Page] = []
    # Sent by a backend that knows the index. With both, the clauses of the tender are kept between questions.
    company_id: UUID | None = None
    tender_id: UUID | None = None


class AnswerOutput(ApiModel):
    """found là false khi hồ sơ không có câu trả lời, khi đó không cần căn cứ."""

    found: bool
    answer: str = Field(min_length=1, max_length=8000)
    citations: list[Citation]


class AnswerResult(AnswerOutput):
    mode: Mode
    # Only set by the clause search. Built by code from what was read, not written by the model.
    explanation: Explanation | None = None
