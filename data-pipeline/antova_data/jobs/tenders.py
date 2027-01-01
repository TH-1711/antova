"""Làm sạch gói thầu, bỏ trùng, tách riêng gói thiếu dữ liệu bắt buộc kèm lý do."""

import json
import re
from datetime import datetime, timezone
from decimal import ROUND_HALF_UP, Decimal, InvalidOperation
from pathlib import Path
from typing import Any

from antova_data.jobs.text import clean_text, parse_time, shorten
from antova_data.lake import Row, raw_file, read_rows, silver_file, write_rows

UNKNOWN_PROVINCE = "Chưa rõ"
MAX_CODE = 30
MAX_PRICE = 10**18
# Cùng cách viết với scripts/tenders/clean.mjs, để bộ lọc tỉnh của app không bị tách đôi.
HCM = re.compile(r"(?:(?:thành phố|tp\.?) ?)?(?:hồ chí minh|hcm)", re.IGNORECASE)
PREFIX = re.compile(r"^(?:tỉnh|thành phố) ", re.IGNORECASE)
OLDEST = datetime.min.replace(tzinfo=timezone.utc)


def clean_tenders(raw: list[Row]) -> tuple[list[Row], list[Row]]:
    """Trả về gói dùng được và gói bị giữ lại. Mỗi mã gói một dòng, bản lấy sau cùng thắng."""
    newest = sorted(raw, key=_age, reverse=True)
    ready: list[Row] = []
    held: list[Row] = []
    seen: set[str] = set()
    for source in newest:
        row = _to_row(source)
        if row["code"] in seen:
            continue
        # Gói không có mã thì không biết có trùng không, nên giữ lại tất cả.
        if row["code"]:
            seen.add(row["code"])
        problem = _problem(row)
        if problem:
            held.append({**row, "url": source.get("detailUrl"), "problem": problem})
        else:
            ready.append(row)
    return ready, held


def run(lake: Path, day: str) -> dict[str, int]:
    raw = read_rows(raw_file(lake, "apify", day))
    ready, held = clean_tenders(raw)
    write_rows(silver_file(lake, "tenders", day), ready)
    write_rows(silver_file(lake, "tenders_held", day), held)
    return {"raw": len(raw), "ready": len(ready), "held": len(held)}


def _age(source: Row) -> tuple[datetime, datetime]:
    return parse_time(source.get("fetchedAt")) or OLDEST, parse_time(source.get("deadlineAt")) or OLDEST


def _to_row(source: Row) -> Row:
    closing = parse_time(source.get("deadlineAt"))
    code = clean_text(source.get("referenceNo"))
    return {
        "code": code.upper() if code else None,
        "name": shorten(clean_text(source.get("title")), 500),
        "investor": shorten(clean_text(source.get("buyer")), 300),
        "category": _category(source),
        "province": _province(source.get("raw")),
        "estimatedPrice": _price(source.get("estimatedValue")),
        "closingAt": closing.astimezone(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ") if closing else None,
    }


def _problem(row: Row) -> str | None:
    if not row["code"] or len(row["code"]) > MAX_CODE:
        return "MISSING_CODE"
    required = {
        "name": "MISSING_NAME", "investor": "MISSING_INVESTOR",
        "closingAt": "MISSING_CLOSING", "estimatedPrice": "MISSING_PRICE",
    }
    return next((problem for field, problem in required.items() if row[field] is None), None)


def _category(source: Row) -> str:
    """Về bốn lĩnh vực app đang lọc. Tên gói nói rõ phần mềm thì ưu tiên hơn loại do cổng ghi."""
    kind = str(source.get("category") or "").strip().lower()
    if "phần mềm" in str(source.get("title") or "").lower():
        return "Phần mềm"
    if kind in ("xl", "works") or "xây lắp" in kind:
        return "Xây lắp"
    if kind in ("hh", "goods") or "hàng hóa" in kind:
        return "Thiết bị"
    if kind in ("tv", "ptv", "services") or "tư vấn" in kind:
        return "Dịch vụ"
    return "Khác"


def _province(raw: Any) -> str:
    """Actor không cam kết cấu trúc của raw, nên sai dạng ở đâu thì coi như chưa rõ ở đó."""
    if isinstance(raw, str):
        try:
            raw = json.loads(raw)
        except ValueError:
            raw = None
    for key in ("locations", "location"):
        places = raw.get(key) if isinstance(raw, dict) else None
        first = places[0] if isinstance(places, list) and places else None
        name = clean_text(first.get("provName")) if isinstance(first, dict) else None
        if name:
            return "TP. Hồ Chí Minh" if HCM.fullmatch(name) else shorten(PREFIX.sub("", name), 100) or UNKNOWN_PROVINCE
    return UNKNOWN_PROVINCE


def _price(value: Any) -> int | None:
    """Giá không đọc được, bằng 0 hoặc quá lớn đều coi là chưa có giá."""
    try:
        price = Decimal(str(value))
    except InvalidOperation:
        return None
    if not price.is_finite() or not 0 < price < MAX_PRICE:
        return None
    return int(price.to_integral_value(ROUND_HALF_UP)) or None
