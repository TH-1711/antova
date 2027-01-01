"""Turns a question in everyday words into the terms that a Vietnamese tender document uses."""

import logging
from typing import Annotated, ClassVar

from pydantic import Field

from app.core.labels import Label, Purpose
from app.errors import AiError
from app.llm.client import Llm
from app.shared import ApiModel

LOG = logging.getLogger(__name__)

INSTRUCTIONS = (
    "question là câu hỏi của nhà thầu về một hồ sơ mời thầu, có thể viết không dấu hoặc bằng lời nói thường. "
    "Trả terms: 6 tới 12 cụm từ có dấu, là thuật ngữ mà hồ sơ mời thầu Việt Nam thường dùng ở đoạn trả lời "
    "câu hỏi đó, cách nhau bằng dấu phẩy. Không trả lời câu hỏi, không thêm số."
)


class Question(ApiModel):
    sent_for: ClassVar[Purpose | None] = Purpose.REWRITE_QUESTION

    question: Annotated[str, Label.FREE_TEXT]


class SearchTerms(ApiModel):
    terms: str = Field(max_length=1000)


def search_terms(question: str, llm: Llm | None) -> str:
    """Empty when there is no model or it fails: the question itself still finds pages, so the user gets an answer."""
    if llm is None:
        return ""
    try:
        return llm.ask(INSTRUCTIONS, Question(question=question), SearchTerms).terms
    except AiError as error:
        # The question may hold business details, so only the kind of failure is logged.
        LOG.warning("Question not rewritten: %s", type(error).__name__)
        return ""
