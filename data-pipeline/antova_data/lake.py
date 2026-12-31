"""Kho file: raw giữ nguyên bản lấy về, silver là bản Spark đã làm sạch. Mỗi ngày một thư mục, chạy lại thì ghi đè."""

import json
from collections.abc import Iterable
from pathlib import Path
from typing import Any


def raw_file(lake: Path, source: str, day: str) -> Path:
    return lake / "raw" / source / f"day={day}" / "part.jsonl"


def silver_dir(lake: Path, table: str, day: str) -> Path:
    return lake / "silver" / table / f"day={day}"


def write_raw(lake: Path, source: str, day: str, rows: Iterable[dict[str, Any]]) -> int:
    """Ghi ra file tạm rồi đổi tên, để lần chạy hỏng giữa chừng không để lại file dở."""
    target = raw_file(lake, source, day)
    target.parent.mkdir(parents=True, exist_ok=True)
    draft = target.with_suffix(".tmp")
    count = 0
    with draft.open("w", encoding="utf-8") as out:
        for row in rows:
            out.write(json.dumps(row, ensure_ascii=False) + "\n")
            count += 1
    draft.replace(target)
    return count


def read_json_rows(folder: Path) -> list[dict[str, Any]]:
    """Đọc thư mục JSON do Spark ghi."""
    files = sorted(folder.glob("part-*.json"))
    return [json.loads(line) for file in files for line in file.read_text(encoding="utf-8").splitlines() if line]
