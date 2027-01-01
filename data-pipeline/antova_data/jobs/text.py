"""Hàm làm sạch chữ và ngày giờ dùng chung cho các job."""

import re
from datetime import datetime
from typing import Any
from zoneinfo import ZoneInfo

# Nguồn không ghi múi giờ thì hiểu là giờ Việt Nam.
ZONE = ZoneInfo("Asia/Ho_Chi_Minh")


def clean_text(value: Any) -> str | None:
    """Bỏ thẻ HTML và khoảng trắng thừa. Chuỗi rỗng thành None."""
    if value is None:
        return None
    text = re.sub(r"<[^>]*>", " ", str(value)).replace("&nbsp;", " ")
    return " ".join(text.split()) or None


def shorten(text: str | None, size: int) -> str | None:
    return text[:size - 1] + "…" if text and len(text) > size else text


def parse_time(value: Any) -> datetime | None:
    """Không đọc được thì None, để job tự quyết giữ hay loại dòng đó."""
    try:
        moment = datetime.fromisoformat(str(value).strip())
    except ValueError:
        return None
    return moment if moment.tzinfo else moment.replace(tzinfo=ZONE)
