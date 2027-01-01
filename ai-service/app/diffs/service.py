"""What an amended tender changed, clause by clause, so only that is read again. No model is involved.

A numbered clause is one unit. Text without numbers is compared line by line, because clauses.py packs it into
blocks whose borders move when a line is added. Units are told apart by a hash of their words, not by their
page, so a clause that only moved to another page is unchanged.
"""

import hashlib
from collections import Counter
from dataclasses import dataclass

from app.diffs.schemas import MAX_LISTED, Change, DiffRequest, DiffResult
from app.etl.clauses import split_clauses
from app.shared import Page

LABEL_CHARS = 120
# For a quote that neither tender holds: it stays, on the page it already has.
KEEP_OWN_PAGE = 0


@dataclass(frozen=True)
class _Unit:
    # Empty for a line without a number.
    number: str
    label: str
    parts: tuple[Page, ...]

    @property
    def hash(self) -> str:
        return hashlib.sha256(_words(" ".join(part.text for part in self.parts)).encode()).hexdigest()


def diff(request: DiffRequest) -> DiffResult:
    old, new = _units(request.before), _units(request.after)
    added = _unmatched(new, old)
    removed = _unmatched(old, new)
    return DiffResult(
        changes=_changes(added, removed)[:MAX_LISTED],
        changed_pages=_pages(added),
        kept_pages=[_kept_page(quote, new, added, request.before) for quote in request.quotes],
    )


def _units(pages: list[Page]) -> list[_Unit]:
    units = []
    for clause in split_clauses(pages):
        if clause.number:
            units.append(_Unit(clause.id, clause.path, clause.parts))
            continue
        for part in clause.parts:
            units += [
                _Unit("", line[:LABEL_CHARS], (part.model_copy(update={"text": line}),))
                for line in part.text.split("\n")
            ]
    return units


def _unmatched(units: list[_Unit], others: list[_Unit]) -> list[_Unit]:
    """A line that appears twice and now three times has one new copy."""
    left = Counter(unit.hash for unit in others)
    found = []
    for unit in units:
        if left[unit.hash]:
            left[unit.hash] -= 1
        else:
            found.append(unit)
    return found


def _changes(added: list[_Unit], removed: list[_Unit]) -> list[Change]:
    gone = {unit.number for unit in removed if unit.number}
    came = {unit.number for unit in added if unit.number}
    return [
        *(_change(unit, "CHANGED" if unit.number in gone else "ADDED") for unit in added),
        *(_change(unit, "REMOVED") for unit in removed if unit.number not in came),
    ]


def _change(unit: _Unit, status: str) -> Change:
    return Change(label=unit.label[:LABEL_CHARS] or f"Trang {unit.parts[0].page}", page=unit.parts[0].page,
                  status=status)


def _pages(units: list[_Unit]) -> list[Page]:
    texts: dict[int, list[str]] = {}
    scanned = set()
    for unit in units:
        for part in unit.parts:
            texts.setdefault(part.page, []).append(part.text)
            if part.scanned:
                scanned.add(part.page)
    return [Page(page=n, text="\n".join(lines), scanned=n in scanned) for n, lines in sorted(texts.items())]


def _kept_page(quote: str, new: list[_Unit], added: list[_Unit], before: list[Page]) -> int | None:
    """A quote may run over several units. It is kept when none of them is new or changed."""
    wanted = _words(quote)
    changed = {id(unit) for unit in added}
    text, spans = "", []
    for unit in new:
        for part in unit.parts:
            start = len(text)
            text += _words(part.text) + " "
            spans.append((start, len(text), part.page, id(unit) in changed))
    at = text.find(wanted)
    while at >= 0:
        touched = [span for span in spans if span[0] < at + len(wanted) and at < span[1]]
        if not any(span[3] for span in touched):
            return touched[0][2]
        at = text.find(wanted, at + 1)
    return _page_when_never_found(wanted, before, text)


def _page_when_never_found(wanted: str, before: list[Page], new_text: str) -> int | None:
    """A quote that neither tender holds, such as one of the sample data, says nothing about a change."""
    unknown = wanted not in _words(" ".join(page.text for page in before)) and wanted not in new_text
    return KEEP_OWN_PAGE if unknown else None


def _words(text: str) -> str:
    return " ".join(text.split())
