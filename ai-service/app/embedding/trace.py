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
from app.embedding.retrieve import FoundBy, Hit, Retrieval, quotable_clause
from app.etl.clauses import Clause
from app.etl.evidence import is_quoted, normalize
from app.etl.links import COUNTED, NOT_COMPOUND, LinkKind
from app.llm.masking import find_quote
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
_LEFT_BLANK = re.compile(
    r"_{3,}|(?:[:|_]|\blà)\s*(?:\[\s*(?:hệ thống|theo e-tbmt|(?:được )?trích xuất)|\.{6,})", re.IGNORECASE,
)
# Longer than any marker, so the text right after a quote is enough to see a blank that follows it.
_AFTER_QUOTE = 60
_ITEM = rf"(?:\d+(?:\.\d+)*|[IVX]+)[A-Z]?\b"
# Names of clauses, chapters and forms, lists included. Their numbers say where to look, they are not values of
# the tender. "hạng mục 5 tỷ đồng" is an amount, "hạng mục 2" is a name.
_NAMES = re.compile(
    rf"(?:E-\s?CDNT|E-\s?BDL|Chương|Mẫu số|{NOT_COMPOUND}Mục|Mục(?=\s+{_ITEM}{COUNTED}))"
    rf"\s+{_ITEM}(?:\s*(?:,|và\b)\s*{_ITEM}{COUNTED})*",
    re.IGNORECASE,
)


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
    quoted, _ = _attribute(found, citations)
    cited = [hit for hit in found.hits if hit.clause.id in quoted]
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
        flags=_flags(found, quoted, citations, answer, other_sources),
    )


def cited_clauses(found: Retrieval, citations: Sequence[Citation]) -> list[Clause]:
    """The clauses a citation quotes."""
    quoted, _ = _attribute(found, citations)
    return [hit.clause for hit in found.hits if hit.clause.id in quoted]


def cited_ids(found: Retrieval, citations: Sequence[Citation]) -> list[str]:
    """The clauses a citation quotes, by their id in the tender."""
    return [clause.id for clause in cited_clauses(found, citations)]


def _matches(found: Retrieval, citation: Citation) -> dict[str, Page]:
    """Every clause the quote fits on the page it names, with that page, read the way grounding reads it."""
    return {
        hit.clause.id: part
        for hit in found.hits for part in quotable_clause(found.graph, hit.clause)
        if part.page == citation.page and is_quoted(normalize(part.text), citation.quote)
    }


def _attribute(found: Retrieval, citations: Sequence[Citation]) -> tuple[dict[str, list[Page]], set[str]]:
    """The quoted pages of each quoted clause, and the clauses that some quote fits and no other.

    A generic quote fits several clauses. It goes to the ones another quote ties to it: the clause itself or its
    data sheet row. When nothing ties it, all are listed as quoted and none is accused of anything.
    """
    matches = [_matches(found, citation) for citation in citations]
    firm = {clause_id for match in matches if len(match) == 1 for clause_id in match}
    quoted: dict[str, list[Page]] = {}
    for match in matches:
        tied = [c for c in match if c in firm or firm.intersection(found.graph.rows_of(c))] if len(match) > 1 else []
        for clause_id in tied or match:
            quoted.setdefault(clause_id, []).append(match[clause_id])
    return quoted, firm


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


def skipped_rows(found: Retrieval, citations: Sequence[Citation]) -> list[tuple[Clause, Clause]]:
    """Instructions that are quoted while the data sheet row with their value for this tender is not.

    Each as the instruction and its row. The row may not have been sent, when it did not fit.
    """
    quoted, firm = _attribute(found, citations)
    skipped = []
    for clause_id in sorted(firm, key=found.graph.position):
        rows = found.graph.rows_of(clause_id)
        if rows and not set(rows) & quoted.keys():
            skipped.append((found.graph.clause(clause_id), found.graph.clause(rows[0])))
    return skipped


def _leaves_blank(citation: Citation, parts: Sequence[Page]) -> bool:
    """True when the quoted words, or the words right after them, leave the value empty."""
    if _LEFT_BLANK.search(citation.quote):
        return True
    needle = normalize(citation.quote)
    for part in (part for part in parts if part.page == citation.page):
        text = normalize(part.text)
        for start, end in find_quote(text, needle):
            # A marker counts only when it begins inside the quote or right where it stops.
            window = text[start:end + _AFTER_QUOTE]
            if any(match.start() <= end - start + 1 for match in _LEFT_BLANK.finditer(window)):
                return True
    return False


def _flags(
    found: Retrieval, quoted: dict[str, list[Page]], citations: Sequence[Citation], answer: str,
    other_sources: Sequence[str],
) -> list[Flag]:
    flags: list[Flag] = []
    parts = [part for clause_parts in quoted.values() for part in clause_parts]
    # Only the quoted page counts: a clause may run on from a typed page to a scanned one.
    if any(part.scanned for part in parts):
        flags.append("FROM_SCAN")
    # Judged at the quoted words: a long clause may leave another value blank that the answer never used.
    if any(_leaves_blank(citation, parts) for citation in citations):
        flags.append("VALUE_LEFT_BLANK")
    if any(found.graph.open_links(clause_id) for clause_id in quoted):
        flags.append("UNRESOLVED_LINK")
    if skipped_rows(found, citations):
        flags.append("PAIRED_ROW_NOT_CITED")
    if _has_unsourced_number(citations, answer, other_sources):
        flags.append("NUMBER_WITHOUT_QUOTE")
    return flags


def _has_unsourced_number(citations: Sequence[Citation], answer: str, other_sources: Sequence[str]) -> bool:
    """True when the answer states a number that nothing it rests on has. Not judged when it rests on nothing."""
    sources = [*(citation.quote for citation in citations), *other_sources]
    return bool(sources and without_source(_NAMES.sub(" ", answer), sources))
