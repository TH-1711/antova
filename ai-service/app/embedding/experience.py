"""Picks the old lost bids that a question about experience is asking for.

The cases come with the request: the backend already knows which ones the company may see. Nothing here is
stored, and likeness is never kept as a link: it is worked out for each question.
"""

import re
from collections.abc import Sequence
from dataclasses import dataclass
from typing import Literal

from app.core.words import fold
from app.etl.relevance import rank_texts
from app.shared import LossCase

# Few enough to read whole, so the model gets them all and nothing has to be guessed by the search.
SEND_UP_TO = 5
# Phrases that ask what happened to the company before. Single words such as "kinh nghiệm" or "từng" are not
# enough: a tender asks for "kinh nghiệm" of the bidder and says what "từng thành viên" must hand in.
_ASKS = re.compile(
    r"\b(?:tung truot|tung bi loai|ca truot|truot thau vi|hay truot|hay bi loai|bai hoc|rut kinh nghiem"
    r"|kinh nghiem tu cac|lan truoc|truoc day|goi truoc|ca cu)\b"
)

# ALL: every case there was. TEXT: shares words with the question. LISTED: taken in the order they came,
# because the question shares no word with any case.
CaseFoundBy = Literal["ALL", "TEXT", "LISTED"]


@dataclass(frozen=True)
class PickedCase:
    case: LossCase
    found_by: CaseFoundBy


def asks_for_experience(question: str) -> bool:
    """A rule, not a model. Read without accents, so a question typed without them is understood too."""
    return _ASKS.search(fold(question)) is not None


def pick_cases(question: str, cases: Sequence[LossCase]) -> list[PickedCase]:
    """A handful is sent whole. From more: the ones that share words with the question, then the first listed."""
    if len(cases) <= SEND_UP_TO:
        return [PickedCase(case, "ALL") for case in cases]
    texts = [f"{case.title}\n{case.category}\n{case.reason}\n{case.lesson}" for case in cases]
    matched = rank_texts(question, texts)[:SEND_UP_TO]
    picked = [PickedCase(cases[index], "TEXT") for index in matched]
    others = (case for index, case in enumerate(cases) if index not in matched)
    return picked + [PickedCase(case, "LISTED") for case in others][:SEND_UP_TO - len(picked)]
