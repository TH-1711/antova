"""Ties clauses together by the references a tender states in words, such as "Mục 18.8 E-CDNT".

Nothing here asks a model. A reference whose target is not among the loaded pages is kept with no target,
because it shows which part of the tender is missing.
"""

import re
from collections.abc import Iterator, Sequence
from dataclasses import dataclass
from typing import Literal

from app.etl.clauses import DATA_ROW_PREFIX, DATA_SHEET_CHAPTER, INSTRUCTIONS_CHAPTER, PATH_SEPARATOR, Clause

LinkKind = Literal["REFERS_TO", "PAIRS_WITH"]

_NUMBER = r"(\d+(?:\.\d+)*)"
# The PDF reader sometimes breaks "E-CDNT" after the hyphen.
_TO_INSTRUCTIONS = re.compile(rf"Mục {_NUMBER} E-\s?CDNT")
_TO_DATA_ROW = re.compile(rf"Mục {_NUMBER} E-\s?BDL")
# "Mục 1 Chương III Nghị định số ..." names a chapter of a law, not of this tender.
_TO_HEADING = re.compile(rf"Mục {_NUMBER} Chương ([IVX]+)\b(?!\s+(?:của\s+)?(?:Nghị định|Luật|Thông tư))")
_HEADING = re.compile(r"^Mục (\d+)\.")


@dataclass(frozen=True)
class Link:
    """quote is the wording on the page that states the reference. A pair made by number quotes the row label."""

    source: str
    target: str | None
    kind: LinkKind
    page: int
    quote: str


def find_links(clauses: Sequence[Clause]) -> list[Link]:
    """One link for each pair of clauses and kind, in reading order. A clause never links to itself."""
    index = _Index(clauses)
    links: dict[tuple[str, str, str], Link] = {}
    for clause in clauses:
        for link in (*_pairs(clause, index), *_references(clause, index)):
            if link.target != link.source:
                links.setdefault((link.source, link.target or link.quote, link.kind), link)
    return list(links.values())


class _Index:
    def __init__(self, clauses: Sequence[Clause]) -> None:
        self._instructions: dict[str, str] = {}
        self._rows: dict[str, str] = {}
        self._headings: dict[tuple[str, str], str] = {}
        for clause in clauses:
            if clause.number.startswith(DATA_ROW_PREFIX):
                self._rows.setdefault(clause.number.removeprefix(DATA_ROW_PREFIX), clause.id)
            elif clause.number and clause.chapter == INSTRUCTIONS_CHAPTER:
                self._instructions.setdefault(clause.number, clause.id)
                # "Mục 18 E-CDNT" names the whole item. Its first sub-clause stands for it.
                self._instructions.setdefault(clause.number.split(".")[0], clause.id)
            for part in clause.path.split(PATH_SEPARATOR):
                if heading := _HEADING.match(part):
                    self._headings.setdefault((clause.chapter, heading[1]), clause.id)

    def instruction(self, number: str) -> str | None:
        return self._instructions.get(number)

    def row(self, number: str) -> str | None:
        return self._rows.get(number)

    def in_chapter(self, chapter: str, number: str) -> str | None:
        """What "Mục 18.2 Chương I" names: an instruction, a data sheet row, or a heading of another chapter."""
        if chapter == INSTRUCTIONS_CHAPTER and (found := self.instruction(number)):
            return found
        if chapter == DATA_SHEET_CHAPTER and (found := self.row(number)):
            return found
        return self._headings.get((chapter, number.split(".")[0]))


def _pairs(clause: Clause, index: _Index) -> Iterator[Link]:
    """A data sheet row fills in the instruction with the same number, so the two are read together."""
    if not clause.number.startswith(DATA_ROW_PREFIX):
        return
    target = index.instruction(clause.number.removeprefix(DATA_ROW_PREFIX))
    yield Link(clause.id, target, "PAIRS_WITH", clause.page, clause.number)
    if target:
        yield Link(target, clause.id, "PAIRS_WITH", clause.page, clause.number)


def _references(clause: Clause, index: _Index) -> Iterator[Link]:
    for part in clause.parts:
        for match in _TO_INSTRUCTIONS.finditer(part.text):
            yield Link(clause.id, index.instruction(match[1]), "REFERS_TO", part.page, match[0])
        for match in _TO_DATA_ROW.finditer(part.text):
            yield Link(clause.id, index.row(match[1]), "REFERS_TO", part.page, match[0])
        for match in _TO_HEADING.finditer(part.text):
            yield Link(clause.id, index.in_chapter(match[2], match[1]), "REFERS_TO", part.page, match[0])
