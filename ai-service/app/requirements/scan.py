"""Requirements read from scanned pages always go to a person. OCR can turn ≤ into < or 700 into 70."""

from collections.abc import Callable, Iterable
from typing import TypeVar

from app.core.text import text
from app.requirements.criteria import Requirement
from app.requirements.schemas import Unproven
from app.shared import Page

T = TypeVar("T")


def split_scanned(items: Iterable[T], pages: Iterable[Page], page_of: Callable[[T], int]) -> tuple[list[T], list[T]]:
    """Items from text pages, then items from scanned pages."""
    scanned = {page.page for page in pages if page.scanned}
    from_text: list[T] = []
    from_scan: list[T] = []
    for item in items:
        (from_scan if page_of(item) in scanned else from_text).append(item)
    return from_text, from_scan


def scan_reason(page: int) -> str:
    return text("requirement.FROM_SCAN", page=page)


def for_review(items: Iterable[Requirement]) -> list[Unproven]:
    """Keeps what the gate already found wrong next to the warning about the scan."""
    return [
        Unproven(name=item.name, page=item.sources[0].page, quote=item.sources[0].quote,
                 reason=" ".join([scan_reason(item.sources[0].page), *item.notes]))
        for item in items
    ]
