"""User-facing text, looked up by code."""

import json
from pathlib import Path

FOLDER = Path(__file__).resolve().parents[1] / "text"
TEXT: dict[str, str] = {}
for file in sorted(FOLDER.glob("*_vi.json")):
    TEXT.update(json.loads(file.read_text(encoding="utf-8")))


def text(code: str, **values: object) -> str:
    """Words shown to the user for a code."""
    return TEXT[code].format(**values)
