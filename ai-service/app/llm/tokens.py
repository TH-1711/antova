"""Đếm token và chặn nội dung quá dài trước khi gửi, để không trả tiền cho lệnh gọi chắc chắn hỏng."""

import json
import math
from typing import Any

from app.errors import DocumentTooLong

# Mức 65.000 của mô hình tính cả câu trả lời (tối đa 16.000). Phần dư dành cho sai số khi ước lượng.
MAX_INPUT_TOKENS = 44_000


def count_tokens(text: str) -> int:
    """Ước lượng hai ký tự một token, chưa đo với mô hình nào.

    Không dùng bộ đếm của LiteLLM: nó đang đếm theo byte (xem library.py) nên đếm dư nhiều với tiếng Việt.
    """
    return math.ceil(len(text) / 2)


def check_length(messages: list[dict[str, str]], schema: dict[str, Any]) -> None:
    """Đếm đúng phần sẽ gửi: hướng dẫn, dữ liệu đã che và schema."""
    parts = [message["content"] for message in messages]
    if count_tokens("\n".join([*parts, json.dumps(schema, ensure_ascii=False)])) > MAX_INPUT_TOKENS:
        raise DocumentTooLong("Hồ sơ quá dài để AI đọc trong một lần. Nạp ít trang hơn, chỉ giữ phần cần xem, rồi chạy lại.")
