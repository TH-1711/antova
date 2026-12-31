"""User-facing text, looked up by code."""

import json
import unicodedata
from pathlib import Path
from typing import Any

FOLDER = Path(__file__).resolve().parents[1] / "text"
TEXT: dict[str, str] = {}
for file in sorted(FOLDER.glob("*_vi.json")):
    words = json.loads(file.read_text(encoding="utf-8"))
    if TEXT.keys() & words.keys():
        # The later file used to win without a word, so the text shown depended on the file names.
        raise ValueError(f"{file.name} repeats codes of another text file: {sorted(TEXT.keys() & words.keys())}")
    TEXT.update(words)


def text(
    code: str, *, page: int | str | None = None, pages: int | None = None, limit: int | None = None,
    detail: str | None = None, reason: str | None = None, file: str | None = None, value: str | None = None,
    found: str | None = None, wanted: str | None = None, start: str | None = None,
) -> str:
    """Words shown to the user for a code. Every gap a text file may have is a parameter here, so a misspelled
    one fails where it is written. A new gap in a file needs a new parameter."""
    given = {
        "page": page, "pages": pages, "limit": limit, "detail": detail, "reason": reason, "file": file,
        "value": value, "found": found, "wanted": wanted, "start": start,
    }
    return TEXT[code].format_map({name: value for name, value in given.items() if value is not None})


def without_hidden(value: Any) -> Any:
    """Copied text may carry characters nobody sees. Postgres refuses the zero character, and a zero width space
    inside a word hides that word from the guardrail."""
    if isinstance(value, str):
        return "".join(char for char in value if char != "\0" and unicodedata.category(char) != "Cf")
    if isinstance(value, dict):
        return {key: without_hidden(item) for key, item in value.items()}
    return [without_hidden(item) for item in value] if isinstance(value, list) else value
