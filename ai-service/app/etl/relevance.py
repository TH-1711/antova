"""Chọn các trang liên quan tới một câu hỏi bằng cách so chữ (BM25), không cần mô hình hay database."""

import math
import re
import unicodedata
from collections import Counter

from app.shared import Page

_WORD = re.compile(r"\w+")
# Hằng số thông dụng của BM25: mức bão hòa khi một từ lặp lại, và mức phạt trang dài.
_K, _B = 1.5, 0.75


def pick_pages(question: str, pages: list[Page], max_chars: int) -> list[Page]:
    """Các trang điểm cao nhất vừa trong max_chars, xếp lại theo thứ tự trang. Hồ sơ ngắn thì giữ nguyên."""
    if sum(len(page.text) for page in pages) <= max_chars:
        return pages
    scores = _scores(question, pages)
    ranked = sorted((page for page in pages if scores[page.page] > 0), key=lambda page: -scores[page.page])
    picked, size = [], 0
    for page in ranked:
        if size + len(page.text) <= max_chars:
            picked.append(page)
            size += len(page.text)
    return sorted(picked, key=lambda page: page.page)


def _scores(question: str, pages: list[Page]) -> dict[int, float]:
    # Người dùng hay gõ không dấu. Khi đó bỏ dấu cả hai phía để so được.
    unmarked = _unmark(question) == question
    counts = {page.page: Counter(_terms(_unmark(page.text) if unmarked else page.text)) for page in pages}
    lengths = {number: sum(count.values()) for number, count in counts.items()}
    average = sum(lengths.values()) / len(lengths) or 1
    scores = dict.fromkeys(counts, 0.0)
    for term in set(_terms(question)):
        containing = sum(term in count for count in counts.values())
        weight = math.log(1 + (len(pages) - containing + 0.5) / (containing + 0.5))
        for number, count in counts.items():
            times = count[term]
            scores[number] += weight * times * (_K + 1) / (times + _K * (1 - _B + _B * lengths[number] / average))
    return scores


def _terms(text: str) -> list[str]:
    """Từ đơn và cặp từ liền nhau, vì phần lớn từ tiếng Việt gồm hai tiếng."""
    words = _WORD.findall(unicodedata.normalize("NFC", text).casefold())
    return words + [f"{left} {right}" for left, right in zip(words, words[1:], strict=False)]


def _unmark(text: str) -> str:
    letters = unicodedata.normalize("NFD", text.replace("đ", "d").replace("Đ", "D"))
    return "".join(letter for letter in letters if not unicodedata.combining(letter))
