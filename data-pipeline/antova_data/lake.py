"""Kho file: raw giữ nguyên bản lấy về, silver là bản đã làm sạch. Mỗi ngày một thư mục, chạy lại thì ghi đè."""

import json
from collections.abc import Iterable
from pathlib import Path
from typing import Any

Row = dict[str, Any]


def raw_file(lake: Path, source: str, day: str) -> Path:
    return lake / "raw" / source / f"day={day}" / "part.jsonl"


def silver_file(lake: Path, table: str, day: str) -> Path:
    return lake / "silver" / table / f"day={day}" / "part.jsonl"


def write_rows(target: Path, rows: Iterable[Row]) -> int:
    """Ghi ra file tạm rồi đổi tên, để lần chạy hỏng giữa chừng không để lại file dở."""
    target.parent.mkdir(parents=True, exist_ok=True)
    draft = target.with_suffix(".tmp")
    count = 0
    with draft.open("w", encoding="utf-8") as out:
        for row in rows:
            out.write(json.dumps(row, ensure_ascii=False) + "\n")
            count += 1
    draft.replace(target)
    return count


def read_rows(file: Path) -> list[Row]:
    """File chưa có nghĩa là nguồn đó bị bỏ qua, coi như không có dòng nào."""
    if not file.exists():
        return []
    # Không dùng splitlines: nó cắt cả ở ký tự xuống dòng kiểu Unicode nằm trong chuỗi JSON.
    with file.open(encoding="utf-8") as lines:
        return [json.loads(line) for line in lines if line.strip()]
