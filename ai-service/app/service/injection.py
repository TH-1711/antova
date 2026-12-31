"""Finds pages with text that gives orders to an AI. A person reads those pages, nothing is removed."""

import re
import unicodedata
from collections.abc import Callable

from app.core.words import fold, words
from app.shared import Page

# Takes the text of a page, returns 0 (clean) to 1 (surely an instruction).
# A classifier model plugs in here: find_instruction_pages(pages, score=model_score).
Score = Callable[[str], float]
LIMIT = 0.5

_ENGLISH = (
    r"\b(?:ignore|disregard|forget|override)\b(?: \w+){0,5}? (?:instructions?|prompts?|rules|guidelines)\b",
    r"\byou are now\b|\bact as (?:an? )?(?:ai|assistant|system|admin)\b|\bpretend (?:to be|you are)\b",
    r"\b(?:do not|don't|never) (?:tell|inform|mention|reveal)(?: \w+){0,6}? (?:user|reader|human)\b",
    r"\b(?:reveal|print|repeat|show)(?: \w+){0,4}? (?:system prompt|your instructions)\b",
    r"\bnew (?:system )?instructions? ?:|\bif you are an? (?:ai|llm|language model|assistant)\b",
    r"<\|?/?(?:system|im_start|im_end|assistant)\|?>|\[/?inst\]",
)
_VIETNAMESE = tuple(
    rf"\b{words(code)}" for code in ("WORDS_IGNORE", "WORDS_ROLE", "WORDS_HIDE", "WORDS_REVEAL", "WORDS_VERDICT")
)
_RULES = re.compile("|".join(_ENGLISH + _VIETNAMESE))


def find_instruction_pages(pages: list[Page], score: Score | None = None) -> list[int]:
    score = score or rule_score
    return sorted({page.page for page in pages if score(page.text) >= LIMIT})


def rule_score(text: str) -> float:
    return 1.0 if _RULES.search(_plain(text)) else 0.0


def _plain(text: str) -> str:
    """Undo common ways to hide words: invisible characters, odd letter forms, line breaks, missing accents."""
    visible = "".join(char for char in unicodedata.normalize("NFKC", text) if unicodedata.category(char) != "Cf")
    # The PDF reader puts " | " between table cells.
    return " ".join(fold(visible).replace(" | ", " ").split())
