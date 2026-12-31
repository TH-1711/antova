"""Vietnamese vocabulary used by the rules. The words live in app/rules/guardrail.yaml, not in the code."""

import unicodedata
from functools import lru_cache

from app.core.rules import WORDS


def words(code: str) -> str:
    """Regex that matches any of the words, separated by | in the file."""
    return f"(?:{WORDS[code]})".replace(" ", r"\s+")


def fold(text: str) -> str:
    """Lower case without accents. One character in, one out, so spans also fit the NFC text."""
    return "".join(_base(char) for char in text)


@lru_cache(maxsize=4096)
def _base(char: str) -> str:
    return "d" if char in "\u0111\u0110" else unicodedata.normalize("NFD", char)[0].lower()[0]
