from typing import Annotated, ClassVar

from pydantic import Field

from app.core.labels import Label, Purpose
from app.shared import ApiModel, BidContext, Citation, Mode, Page


class AnswerRequest(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.ANSWER

    question: Annotated[str, Label.FREE_TEXT] = Field(min_length=1, max_length=1000)
    context: BidContext
    pages: list[Page] = []


class AnswerOutput(ApiModel):
    """found là false khi hồ sơ không có câu trả lời, khi đó không cần căn cứ."""

    found: bool
    answer: str = Field(min_length=1, max_length=8000)
    citations: list[Citation]


class AnswerResult(AnswerOutput):
    mode: Mode
