"""Splits tender pages into clauses, the unit that search, references and citations all point at.

Three kinds: the numbered items of Chương I (18.1, 18.8), the rows of the Chương II data sheet (E-CDNT 18.2),
and packed paragraphs everywhere else. Text is kept as it is on the page, so a quote from a clause is a quote
from that page.
"""

import re
from dataclasses import dataclass, field

from app.etl.sections import chapter_heading, is_item_heading
from app.shared import Page

# The chapter whose items are numbered 18., 18.1., and that the rest of the tender calls "Mục 18.8 E-CDNT".
INSTRUCTIONS_CHAPTER = "I"
# The chapter of the data sheet, whose rows give each instruction its value for this tender.
DATA_SHEET_CHAPTER = "II"
DATA_ROW_PREFIX = "E-CDNT "
# Paragraphs without a number of their own are packed up to this size, about one screen of text.
PACK_CHARS = 1_500
# A numbered clause that keeps growing has lost its end, for example when a chapter heading was not recognised.
MAX_CLAUSE_CHARS = 8_000
PATH_SEPARATOR = " > "

# The PDF reader sometimes breaks "E-CDNT" after the hyphen.
_DATA_ROW = re.compile(r"^E-\s?CDNT (\d+(?:\.\d+)*)\b")
# A table row: the item title in the first cell, its text in the second.
_ITEM_ROW = re.compile(r"^(\d{1,2})\. ([^|]{2,90}) \| (.*)$")
# The same item in plain text, where no cell border tells the title from the text.
_ITEM_LINE = re.compile(r"^(\d{1,2})\. (.*)$")
# A row that continues from the page before has an empty first cell.
_EMPTY_CELL = "|"


@dataclass(frozen=True)
class Clause:
    """One unit a reader can cite. parts keep each page apart, because a citation names one page."""

    id: str
    chapter: str
    number: str
    path: str
    parts: tuple[Page, ...]

    @property
    def text(self) -> str:
        return "\n".join(part.text for part in self.parts)

    @property
    def page(self) -> int:
        return self.parts[0].page

    @property
    def scanned(self) -> bool:
        return any(part.scanned for part in self.parts)


@dataclass
class _Draft:
    chapter: str
    number: str
    path: str
    lines: list[tuple[Page, str]] = field(default_factory=list)

    @property
    def size(self) -> int:
        return sum(len(text) + 1 for _, text in self.lines)


def split_clauses(pages: list[Page]) -> list[Clause]:
    """Every line of every page ends up in exactly one clause, in reading order."""
    splitter = _Splitter()
    lines = [
        (page, text) for page in pages for line in page.text.split("\n")
        if (text := line.strip().removeprefix(_EMPTY_CELL).strip())
    ]
    for index, (page, text) in enumerate(lines):
        splitter.add(page, text, _line_after(lines, index))
    return splitter.finish()


def _line_after(lines: list[tuple[Page, str]], index: int) -> str:
    """The next line of the tender, past the chapter heading a new page may repeat."""
    return next((text for _, text in lines[index + 1:index + 3] if not chapter_heading(text)), "")


class _Splitter:
    def __init__(self) -> None:
        self._done: list[_Draft] = []
        self._open: _Draft | None = None
        self._chapter = ""
        self._chapter_title = ""
        self._heading = ""
        self._item = 0
        self._item_title = ""
        self._sub = 0
        # Once an item came as a table row, a numbered line is a list inside an item, not the next item.
        self._in_rows = False
        # A line numbered "1." inside an item opens a list, whose next lines must not pass for the next items.
        self._in_list = False

    def add(self, page: Page, text: str, following: str) -> None:
        chapter = chapter_heading(text)
        if chapter and chapter[0] == self._chapter:
            # The heading again at the top of a page: the item that runs over the page break goes on.
            return
        if chapter:
            self._chapter, self._chapter_title = chapter[0], f"Chương {chapter[0]}. {chapter[1]}"
            self._heading, self._item, self._in_rows, self._in_list = "", 0, False, False
            # The heading is in the path of every clause below it. On its own it would match any question.
            self._start("")
            return
        if is_item_heading(text):
            self._heading, self._item = text, 0
            self._start("")
        elif row := _DATA_ROW.match(text):
            self._item = 0
            self._start(f"{DATA_ROW_PREFIX}{row[1]}")
        elif self._chapter == INSTRUCTIONS_CHAPTER and (body := self._begin_item(text, following)) is not None:
            text = body
        if self._item:
            self._add_item_text(page, text)
        else:
            self._append(page, text)

    def finish(self) -> list[Clause]:
        self._close()
        counts: dict[str, int] = {}
        return [_clause(draft, counts) for draft in self._done]

    def _begin_item(self, text: str, following: str) -> str | None:
        """The text that follows the item title, or None when the line does not begin an item."""
        row = _ITEM_ROW.match(text)
        if row and int(row[1]) > self._item:
            number, title, body = int(row[1]), row[2].strip(), row[3]
            self._in_rows = True
        elif plain := self._plain_item(text, following):
            number, title, body = plain
        else:
            return None
        self._close()
        self._item, self._sub = number, 0
        self._item_title = f"{number}. {title}".strip()
        return body

    def _plain_item(self, text: str, following: str) -> tuple[int, str, str] | None:
        """An item without cell borders, told from a numbered list inside an item by its first sub-clause or its place."""
        line = _ITEM_LINE.match(text)
        if not line:
            return None
        number = int(line[1])
        if self._in_rows:
            # Among table rows only the next item is taken, and only with its first sub-clause right below.
            confirmed = number == self._item + 1 and re.match(rf"{number}\.1\.? ", following)
            return (number, line[2].strip(), "") if confirmed else None
        if number <= self._item:
            self._in_list = self._in_list or number == 1
            return None
        title, found, rest = line[2].partition(f"{number}.1. ")
        if found:
            self._in_list = False
            return number, title.strip(), f"{number}.1. {rest}"
        # An item without sub-clauses has nothing but its place in the count to show for itself.
        return (number, "", line[2]) if number == self._item + 1 and not self._in_list else None

    def _add_item_text(self, page: Page, text: str) -> None:
        """Sub-clauses run on inside one long cell, so the text is cut where the next number begins a sentence."""
        # Where a sentence ends, "N.n. " starts the next sub-clause. The last dot is sometimes left out.
        before = r"(?:^|(?<=[.:;)\]”\"] ))"
        marker = re.compile(rf"{before}{self._item}\.(\d{{1,2}})(?:\. |(?P<bare> ))")
        start = 0
        for match in marker.finditer(text):
            # A lower number is a mention inside a sentence, not the next sub-clause.
            if int(match[1]) <= self._sub or (match["bare"] and not self._starts_bare(match)):
                continue
            self._append(page, text[start:match.start()])
            self._sub = int(match[1])
            self._start(f"{self._item}.{self._sub}")
            start = match.start()
        self._append(page, text[start:])

    def _starts_bare(self, match: re.Match[str]) -> bool:
        """Without its last dot a number starts a sub-clause only at the head of a line, next in the count and
        before a capital. Anything else is an amount, a date or a decimal of a sentence."""
        rest = match.string[match.end():]
        next_one = match.start() == 0 and int(match[1]) == self._sub + 1
        return next_one and rest[:1].isupper() and not rest.startswith(("VND", "USD"))

    def _append(self, page: Page, text: str) -> None:
        text = text.strip()
        if not text:
            return
        draft = self._open
        if draft is None:
            # An item without sub-clauses carries its own text. Other text has no number.
            draft = self._start(str(self._item) if self._item else "")
        elif draft.lines and draft.size + len(text) > (MAX_CLAUSE_CHARS if draft.number else PACK_CHARS):
            draft = self._start("")
        draft.lines.append((page, text))

    def _start(self, number: str) -> _Draft:
        self._close()
        self._open = _Draft(self._chapter, number, self._path(number))
        return self._open

    def _close(self) -> None:
        if self._open and self._open.lines:
            self._done.append(self._open)
        self._open = None

    def _path(self, number: str) -> str:
        above = self._item_title if self._item else self._heading
        own = number if number != str(self._item) else ""
        return PATH_SEPARATOR.join(part for part in (self._chapter_title, above, own) if part)


def _clause(draft: _Draft, counts: dict[str, int]) -> Clause:
    by_page: dict[int, list[str]] = {}
    scanned: set[int] = set()
    for page, text in draft.lines:
        by_page.setdefault(page.page, []).append(text)
        if page.scanned:
            scanned.add(page.page)
    parts = tuple(Page(page=n, text="\n".join(texts), scanned=n in scanned) for n, texts in by_page.items())
    name = draft.number or f"p{parts[0].page}"
    base = f"{draft.chapter or '-'}/{name}"
    counts[base] = counts.get(base, 0) + 1
    # Paragraphs have no number, and a sloppy tender can repeat one, so the id says which one this is.
    numbered_once = bool(draft.number) and counts[base] == 1
    return Clause(base if numbered_once else f"{base}#{counts[base]}", draft.chapter, draft.number, draft.path, parts)
