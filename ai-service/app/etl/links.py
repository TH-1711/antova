"""Ties clauses together by the references a tender states in words, such as "Mục 18.8 E-CDNT".

Nothing here asks a model. A reference whose target is not among the loaded pages is kept with no target,
because it shows which part of the tender is missing.
"""

import re
from collections import defaultdict
from collections.abc import Iterator, Sequence
from dataclasses import dataclass
from typing import Literal

from app.etl.clauses import DATA_ROW_PREFIX, DATA_SHEET_CHAPTER, INSTRUCTIONS_CHAPTER, PATH_SEPARATOR, Clause

LinkKind = Literal["REFERS_TO", "PAIRS_WITH"]

_NUMBER = r"\d+(?:\.\d+)*"
# A space that stays on the line.
_SPACE = r"[^\S\n]"
# "danh mục 18" or "hạng mục 2" counts goods, it does not name a clause. Also typed without accents.
NOT_COMPOUND = (
    r"(?<!(?i:danh)\s)(?<!(?i:h[ạa]ng)\s)(?<!(?i:chuy[êe]n)\s)(?<!(?i:ti[ểe]u)\s)(?<!(?i:[đd][ềe])\s)"
)
# A number followed by a unit is an amount, as in "Mục 18 và 5 ngày".
COUNTED = r"(?![\d.,]*\s*(?:%|(?i:ngày|tháng|năm|giờ|tỷ|triệu|nghìn|đồng|VND)\b))"
NUMBER_LIST = rf"{_NUMBER}(?:{_SPACE}*(?:,|và\b|va\b){_SPACE}*{_NUMBER}{COUNTED})*"
_MENTION = rf"{NOT_COMPOUND}[Mm]ục{_SPACE}+(?P<numbers>{NUMBER_LIST})"
# "Mục 2 Chương III", "Mục 2, Chương III", "Mục 2 của Chương III".
_OF = rf"{_SPACE}*,?{_SPACE}*(?:của{_SPACE}+)?"
# The PDF reader sometimes breaks "E-CDNT" after the hyphen.
_TO_INSTRUCTIONS = re.compile(rf"{_MENTION}{_OF}E-\s?CDNT")
_TO_DATA_ROW = re.compile(rf"{_MENTION}{_OF}E-\s?BDL")
# The other order, "E-CDNT 18.2". Before a cell border it labels a row, before "Chương này" it may mean a row.
_INSTRUCTIONS_FIRST = re.compile(
    rf"E-\s?CDNT{_SPACE}+(?P<numbers>{NUMBER_LIST})(?![\d.]*\s*(?:\([a-zđ]\)\s*)?(?:\||Chương này))"
)
# "Mục 1 Chương III Nghị định số ..." names a chapter of a law, not of this tender.
_TO_HEADING = re.compile(
    rf"{_MENTION}{_OF}Chương{_SPACE}+(?P<chapter>[IVX]+)\b(?!\s*,?\s*(?:của\s+)?(?:Nghị định|Luật|Thông tư))"
)
_HEADING = re.compile(r"^Mục (\d+)\.")
# A heading copied into the table of contents ends in its page number.
_CONTENTS_LINE = re.compile(r"(?:\.{2,}|…|\s)\s*\d{1,3}$")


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
        for number, link in (*_pairs(clause, index), *_references(clause, index)):
            if link.target != link.source:
                # Numbers of one list share their quote, so an open link is told apart by its number.
                links.setdefault((link.source, link.target or f"{link.quote}#{number}", link.kind), link)
    return list(links.values())


class _Index:
    def __init__(self, clauses: Sequence[Clause]) -> None:
        self._instructions: dict[str, str] = {}
        self._rows: dict[str, str] = {}
        self._headings: dict[tuple[str, str], list[tuple[str, Clause]]] = defaultdict(list)
        for clause in clauses:
            if clause.number.startswith(DATA_ROW_PREFIX):
                self._rows.setdefault(clause.number.removeprefix(DATA_ROW_PREFIX), clause.id)
            elif clause.number and clause.chapter == INSTRUCTIONS_CHAPTER:
                self._instructions.setdefault(clause.number, clause.id)
                # "Mục 18 E-CDNT" names the whole item. Its first sub-clause stands for it.
                self._instructions.setdefault(clause.number.split(".")[0], clause.id)
            for part in clause.path.split(PATH_SEPARATOR):
                if heading := _HEADING.match(part):
                    self._headings[clause.chapter, heading[1]].append((part, clause))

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
        return self._under_heading(chapter, number)

    def _under_heading(self, chapter: str, number: str) -> str | None:
        """The first clause of a heading. For "2.2", the one of its clauses that has a line numbered so."""
        found = self._headings.get((chapter, number.split(".")[0]))
        if not found:
            return None
        clauses = [clause for heading, clause in found if not _CONTENTS_LINE.search(heading)]
        # Only contents lines are left when the heading itself ends in a number: the last one is the real one.
        clauses = clauses or [clause for heading, clause in found if heading == found[-1][0]]
        if "." not in number:
            return clauses[0].id
        line = re.compile(rf"^{re.escape(number)}(?!\.?\d)", re.MULTILINE)
        return next((clause.id for clause in clauses if line.search(clause.text)), None)


def _pairs(clause: Clause, index: _Index) -> Iterator[tuple[str, Link]]:
    """A data sheet row fills in the instruction with the same number, so the two are read together."""
    if not clause.number.startswith(DATA_ROW_PREFIX):
        return
    number = clause.number.removeprefix(DATA_ROW_PREFIX)
    target = index.instruction(number)
    yield number, Link(clause.id, target, "PAIRS_WITH", clause.page, clause.number)
    if target:
        yield number, Link(target, clause.id, "PAIRS_WITH", clause.page, clause.number)


def _references(clause: Clause, index: _Index) -> Iterator[tuple[str, Link]]:
    for part in clause.parts:
        for match in _mentions(part.text):
            for number in re.findall(_NUMBER, match["numbers"]):
                if match.re is _TO_HEADING:
                    target = index.in_chapter(match["chapter"], number)
                elif match.re is _TO_DATA_ROW:
                    target = index.row(number)
                else:
                    target = index.instruction(number)
                yield number, Link(clause.id, target, "REFERS_TO", part.page, match[0])


def _mentions(text: str) -> Iterator[re.Match[str]]:
    """The wordings that name a clause, kind by kind."""
    named = list(_TO_INSTRUCTIONS.finditer(text))
    yield from named
    for match in _INSTRUCTIONS_FIRST.finditer(text):
        line_start = text[text.rfind("\n", 0, match.start()) + 1:match.start()]
        # At the start of a line it is the label of a row. Inside "Mục 5 E-CDNT 2" it ends the form above.
        if line_start.strip("| ") and not any(m.start() < match.start() < m.end() for m in named):
            yield match
    yield from _TO_DATA_ROW.finditer(text)
    yield from _TO_HEADING.finditer(text)
