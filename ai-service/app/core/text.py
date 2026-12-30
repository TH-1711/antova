"""User-facing text, looked up by code."""

import json
from pathlib import Path
from typing import Any

FOLDER = Path(__file__).resolve().parents[1] / "text"
TEXT: dict[str, str] = {}
for file in sorted(FOLDER.glob("*_vi.json")):
    TEXT.update(json.loads(file.read_text(encoding="utf-8")))


def text(code: str, **values: object) -> str:
    """Words shown to the user for a code."""
    return TEXT[code].format(**values)


def without_nul(value: Any) -> Any:
    """Text copied from a PDF may carry an invisible zero character, which Postgres cannot store."""
    if isinstance(value, str):
        return value.replace("\0", "")
    if isinstance(value, dict):
        return {key: without_nul(item) for key, item in value.items()}
    return [without_nul(item) for item in value] if isinstance(value, list) else value
