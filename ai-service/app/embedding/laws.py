"""Legal documents the knowledge base knows, and what the explanation says about the ones a quoted clause names.

Only whether a document is in force on a date. What it requires is for a person to read.
"""

from collections.abc import Mapping, Sequence
from dataclasses import dataclass
from datetime import date
from typing import Literal

from app.etl.clauses import Clause
from app.etl.laws import find_law_citations
from app.shared import ApiModel

# NOT_LOADED: the tender names the document, the knowledge base has no entry for it. Nothing is assumed.
LawStatus = Literal["IN_FORCE", "NOT_IN_FORCE", "NOT_LOADED"]


@dataclass(frozen=True)
class Law:
    """One legal document, shared by every company. valid_to is None while it is in force."""

    id: str
    code: str
    title: str
    valid_from: date
    valid_to: date | None = None


class LawCited(ApiModel):
    """A legal document that a quoted clause names, with the words that name it."""

    document: str
    article: str
    page: int
    quote: str
    status: LawStatus
    valid_from: date | None
    valid_to: date | None


def law_codes(clauses: Sequence[Clause]) -> set[str]:
    return {citation.code for clause in clauses for part in clause.parts for citation in find_law_citations(part.text)}


def cited_laws(clauses: Sequence[Clause], known: Mapping[str, Law], as_of: date) -> list[LawCited]:
    """The documents these clauses name, each article once, with whether the document is in force on as_of."""
    cited: dict[tuple[str, str], LawCited] = {}
    for clause in clauses:
        for part in clause.parts:
            for citation in find_law_citations(part.text):
                law = known.get(citation.code)
                cited.setdefault((citation.code, citation.article), LawCited(
                    document=citation.document, article=citation.article, page=part.page, quote=citation.quote,
                    status=_status(law, as_of), valid_from=law.valid_from if law else None,
                    valid_to=law.valid_to if law else None,
                ))
    return list(cited.values())


def _status(law: Law | None, as_of: date) -> LawStatus:
    if law is None:
        return "NOT_LOADED"
    ended = law.valid_to is not None and as_of > law.valid_to
    return "NOT_IN_FORCE" if as_of < law.valid_from or ended else "IN_FORCE"
