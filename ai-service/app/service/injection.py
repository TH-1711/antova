"""Finds pages with text that gives orders to an AI. A person reads those pages, nothing is removed."""

import re
import unicodedata

from app.core.rules import GUARDRAIL
from app.core.words import fold, words
from app.shared import Page

_RULE = GUARDRAIL["instruction_in_document"]
_VIETNAMESE = [rf"\b{words(code)}" for code in _RULE.words]
_ORDERS = re.compile("|".join([*_RULE.patterns, *_VIETNAMESE]))


def find_instruction_pages(pages: list[Page]) -> list[int]:
    return sorted({page.page for page in pages if has_instruction(page.text)})


def has_instruction(text: str) -> bool:
    """True for text that gives orders to an AI. Also asked of what a tool of an MCP server returns."""
    return bool(_ORDERS.search(_plain(text)))


def _plain(text: str) -> str:
    """Undo common ways to hide words: invisible characters, odd letter forms, line breaks, missing accents."""
    visible = "".join(char for char in unicodedata.normalize("NFKC", text) if unicodedata.category(char) != "Cf")
    # The PDF reader puts " | " between table cells.
    return " ".join(fold(visible).replace(" | ", " ").split())
