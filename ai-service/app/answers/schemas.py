from pydantic import Field

from app.shared import AiRequest, ApiModel, BidContext, Citation, Mode, Page


class AnswerRequest(AiRequest):
    question: str = Field(min_length=1, max_length=1000)
    context: BidContext
    pages: list[Page] = []


class AnswerOutput(ApiModel):
    """found là false khi hồ sơ không có câu trả lời, khi đó không cần căn cứ."""

    found: bool
    answer: str = Field(min_length=1, max_length=8000)
    citations: list[Citation]


class AnswerResult(AnswerOutput):
    mode: Mode
