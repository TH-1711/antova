"""Picks the old lost bids that a question about experience is asking for.

The cases come with the request: the backend already knows which ones the company may see. Nothing here is
stored, and likeness is never kept as a link: it is worked out for each question.
"""

from collections.abc import Sequence
from dataclasses import dataclass
from typing import Literal

from app.etl.evidence import normalize
from app.etl.relevance import rank_texts
from app.shared import LossCase

# Few enough to read whole, so the model gets them all and nothing has to be guessed by the search.
SEND_ALL_UP_TO = 5
# Words that ask what happened before, not what the tender says.
_ASKS = ("từng", "trượt", "kinh nghiệm", "bài học", "ca cũ", "lần trước", "trước đây", "rút ra")

CaseFoundBy = Literal["ALL", "TEXT"]


@dataclass(frozen=True)
class PickedCase:
    case: LossCase
    found_by: CaseFoundBy


def asks_for_experience(question: str) -> bool:
    """A rule, not a model: the words that ask about the past are few and plain."""
    text = normalize(question)
    return any(word in text for word in _ASKS)


def pick_cases(question: str, cases: Sequence[LossCase]) -> list[PickedCase]:
    """A handful is sent whole. From more, the ones that share words with the question, best first."""
    if len(cases) <= SEND_ALL_UP_TO:
        return [PickedCase(case, "ALL") for case in cases]
    texts = [f"{case.title}\n{case.category}\n{case.reason}\n{case.lesson}" for case in cases]
    return [PickedCase(cases[index], "TEXT") for index in rank_texts(question, texts)[:SEND_ALL_UP_TO]]
