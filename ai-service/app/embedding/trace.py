"""Builds the explanation of an answer from what the code did, never from what the model says it did.

A model's account of its own reasoning cannot be checked. Which clauses were read, which reference led to
each of them and which ones the answer quotes can.
"""

import re
from collections.abc import Sequence
from typing import Literal

from pydantic import Field

from app.embedding.experience import CaseFoundBy
from app.embedding.laws import LawCited
from app.embedding.retrieve import FoundBy, Hit, Retrieval
from app.etl.clauses import Clause
from app.etl.evidence import is_quoted, normalize
from app.etl.links import LinkKind
from app.service.numbers import without_source
from app.shared import ApiModel, Citation, Page

# No likelihood is given. What is not certain is named, so a person knows what to check.
Flag = Literal[
    "FROM_SCAN", "VALUE_LEFT_BLANK", "UNRESOLVED_LINK", "PAIRED_ROW_NOT_CITED", "NUMBER_WITHOUT_QUOTE",
    # The first answer quoted an instruction without its data sheet row, so the model was asked once more.
    "ASKED_AGAIN",
    # A quoted clause names a legal document that the knowledge base says is not in force on the day of the answer.
    "LAW_NOT_IN_FORCE",
]
# Every link is made by code for now. The field is here so a link a model proposes can be told apart later.
Origin = Literal["CODE"]

# How a tender marks a value that the bidding system fills in later.
# A value given first, such as "≥ 60 ngày [trích xuất theo E-TBMT]", is not blank.
_LEFT_BLANK = re.compile(r"_{3,}|[:_]\s*\[\s*(?:Hệ thống|Theo E-TBMT)")
# Names of clauses, chapters and forms. Their numbers say where to look, they are not values of the tender.
_NAMES = re.compile(r"(?:E-\s?CDNT|E-\s?BDL|Mục|Chương|Mẫu số)\s+[\dIVX]+(?:\.\d+)*[A-Z]?\b", re.IGNORECASE)


class Passage(ApiModel):
    """One clause on the way to the answer. id is only a short name inside this explanation.

    sent is false for a clause a reference went through that did not fit in what the model read.
    """

    id: str
    number: str
    path: str
    pages: list[int]
    found_by: FoundBy
    sent: bool
    cited: bool


class PathStep(ApiModel):
    """One reference that was followed, with the words on the page that state it."""

    source: str
    target: str
    relation: LinkKind
    # No default: a field left unset is dropped from a response that leaves unset fields out.
    origin: Origin
    page: int
    quote: str


class Scope(ApiModel):
    """How much was searched, so "not found" can be told from "not loaded"."""

    clauses_searched: int
    chapters: list[str]
    unresolved_links: int


class CaseRead(ApiModel):
    """An old lost bid that was given to the model. used is true when the answer names it."""

    id: str
    title: str
    category: str
    same_category: bool
    found_by: CaseFoundBy
    used: bool


class Experience(ApiModel):
    """Only for a question about experience. cases_searched says how many old cases there were to choose from."""

    cases_searched: int
    cases: list[CaseRead]


class Explanation(ApiModel):
    evidence: list[Passage]
    paths: list[PathStep]
    scope: Scope
    flags: list[Flag]
    # Left out of the JSON unless the question asked about experience.
    experience: Experience | None = Field(default=None, exclude_if=lambda value: value is None)
    # Legal documents the quoted clauses name. Left out when they name none.
    laws: list[LawCited] = Field(default=[], exclude_if=lambda laws: not laws)


def explain(
    found: Retrieval, citations: Sequence[Citation], answer: str = "", other_sources: Sequence[str] = (),
) -> Explanation:
    """What was read, why, and which of it the answer quotes. A tender sent whole lists only the quoted clauses.

    other_sources are texts the answer may also take a number from, such as the old cases it was given.
    """
    cited = [hit for hit in found.hits if _quoted_parts(hit, citations)]
    graph = found.graph
    read = [hit for hit in found.hits if hit.found_by != "ALL" or hit in cited]
    shown = sorted([*read, *found.skipped], key=lambda hit: graph.position(hit.clause.id))
    names = {hit.clause.id: f"K{number}" for number, hit in enumerate(shown, 1)}
    return Explanation(
        evidence=[
            Passage(
                id=names[hit.clause.id], number=hit.clause.number, path=hit.clause.path,
                pages=[part.page for part in hit.clause.parts], found_by=hit.found_by,
                sent=hit in read, cited=hit in cited,
            )
            for hit in shown
        ],
        paths=_paths(shown, names),
        scope=Scope(
            clauses_searched=len(graph.clauses),
            chapters=list(dict.fromkeys(clause.chapter for clause in graph.clauses if clause.chapter)),
            unresolved_links=graph.open_link_count,
        ),
        flags=_flags(found, cited, citations, answer, other_sources),
    )


def cited_clauses(found: Retrieval, citations: Sequence[Citation]) -> list[Clause]:
    """The clauses a citation quotes."""
    return [hit.clause for hit in found.hits if _quoted_parts(hit, citations)]


def cited_ids(found: Retrieval, citations: Sequence[Citation]) -> list[str]:
    """The clauses a citation quotes, by their id in the tender."""
    return [hit.clause.id for hit in found.hits if _quoted_parts(hit, citations)]


def _quoted_parts(hit: Hit, citations: Sequence[Citation]) -> list[Page]:
    """The pages of this clause that a citation quotes, on the page the citation names."""
    return [
        part for part in hit.clause.parts
        if any(part.page == c.page and is_quoted(normalize(part.text), c.quote) for c in citations)
    ]


def _paths(shown: Sequence[Hit], names: dict[str, str]) -> list[PathStep]:
    """The references between the shown clauses, each once, in the order they were followed."""
    steps: dict[tuple[str, str, str], PathStep] = {}
    for hit in shown:
        for link in hit.trail:
            if link.target in names and link.source in names:
                steps.setdefault((link.source, link.target, link.kind), PathStep(
                    source=names[link.source], target=names[link.target], relation=link.kind,
                    origin="CODE", page=link.page, quote=link.quote,
                ))
    return list(steps.values())


def skipped_rows(found: Retrieval, citations: Sequence[Citation]) -> list[tuple[str, str]]:
    """Instructions that are quoted while the data sheet row with their value for this tender is not.

    Each as the number of the instruction and the number of its row, for example ("12.1", "E-CDNT 12.1").
    """
    quoted = set(cited_ids(found, citations))
    skipped = []
    for clause_id in sorted(quoted, key=found.graph.position):
        rows = found.graph.rows_of(clause_id)
        if rows and not quoted & set(rows):
            skipped.append((found.graph.clause(clause_id).number, found.graph.clause(rows[0]).number))
    return skipped


def _flags(
    found: Retrieval, cited: Sequence[Hit], citations: Sequence[Citation], answer: str, other_sources: Sequence[str],
) -> list[Flag]:
    flags: list[Flag] = []
    # Only the quoted page counts: a clause may run on from a typed page to a scanned one.
    if any(part.scanned for hit in cited for part in _quoted_parts(hit, citations)):
        flags.append("FROM_SCAN")
    # Judged on the quoted words: a long clause may leave another value blank that the answer never used.
    if any(_LEFT_BLANK.search(citation.quote) for citation in citations):
        flags.append("VALUE_LEFT_BLANK")
    if any(found.graph.open_links(hit.clause.id) for hit in cited):
        flags.append("UNRESOLVED_LINK")
    if skipped_rows(found, citations):
        flags.append("PAIRED_ROW_NOT_CITED")
    sources = [*(citation.quote for citation in citations), *other_sources]
    if sources and without_source(_NAMES.sub(" ", answer), sources):
        flags.append("NUMBER_WITHOUT_QUOTE")
    return flags
