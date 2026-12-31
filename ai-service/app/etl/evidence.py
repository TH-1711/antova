"""Đối chiếu từng câu trích với trang nguồn. Câu sai chỉ bị giữ lại để người xem, không làm hỏng cả lần chạy."""

import re
import unicodedata
from dataclasses import dataclass

from app.llm.masking import mask
from app.shared import Page

# Câu trích ngắn hơn mức này thì chỗ nào cũng có, không chứng minh được gì.
MIN_QUOTE = 8
NEGATIONS = {"không", "chưa", "chẳng", "trừ"}

_INLINE_EXAMPLE = re.compile(r"\((?:ví|Ví) dụ[^)]*\)?|Ví dụ.*$")
_NUMBERED_EXAMPLE = re.compile(r"^\W*Ví dụ \d+\s*:")
# Ví dụ có đánh số kéo dài qua nhiều đoạn, tới khi sang ghi chú, đề mục hoặc ý khác.
_AFTER_EXAMPLE = re.compile(r"^(\(\d+\)|Mục \d|Chương [IVX]|Phần \d|\d+\.\d|- (?!Ví dụ))")
_BRACKET = re.compile(r"\[[^\]]*\]?")

Span = tuple[int, int]


@dataclass(frozen=True)
class _Source:
    text: str
    examples: tuple[Span, ...]
    instructions: tuple[Span, ...]


class Evidence:
    """Chỉ mục các trang nguồn. Nạp cả tài liệu một lần, vì ví dụ minh họa có thể vắt qua hai trang."""

    def __init__(self, pages: list[Page]) -> None:
        self._sources: dict[int, _Source] = {}
        in_example = False
        for page in pages:
            source, in_example = _index(page.text, in_example)
            self._sources[page.page] = source

    def problem(self, page: int, quote: str) -> str | None:
        """Lý do câu trích không dùng được, hoặc None nếu dùng được."""
        needle = normalize(quote)
        if len(needle) < MIN_QUOTE:
            return "Câu trích quá ngắn, không đủ làm căn cứ."
        source = self._sources.get(page)
        found = _occurrences(source.text, needle) if source else []
        if not source or not found:
            others = [n for n in self.pages_with(quote) if n != page]
            hint = f" Câu này nằm ở trang {', '.join(map(str, others))}." if others else ""
            return f"Không thấy câu trích ở trang {page}.{hint}"
        problems = [_context_problem(source, span) for span in found]
        return None if None in problems else problems[0]

    def pages_with(self, quote: str) -> list[int]:
        """Mọi trang có câu trích ở ngữ cảnh dùng được."""
        needle = normalize(quote)
        return [
            number for number, source in self._sources.items()
            if any(_context_problem(source, span) is None for span in _occurrences(source.text, needle))
        ]


def normalize(text: str) -> str:
    """Mô hình chỉ thấy bản đã che, và hay gộp dòng, nên so sau khi che và gộp khoảng trắng."""
    return _collapse(text).casefold()


def _collapse(text: str) -> str:
    return " ".join(unicodedata.normalize("NFC", mask(text)).split())


def _index(text: str, in_example: bool) -> tuple[_Source, bool]:
    parts: list[str] = []
    examples: list[Span] = []
    offset = 0
    for raw in text.split("\n"):
        line = _collapse(raw)
        if not line:
            # Dòng trống sẽ thành hai dấu cách liền nhau, làm câu trích vắt qua nó không khớp.
            continue
        if _NUMBERED_EXAMPLE.match(line):
            in_example = True
        elif _AFTER_EXAMPLE.match(line):
            in_example = False
        spans = [(0, len(line))] if in_example else [m.span() for m in _INLINE_EXAMPLE.finditer(line)]
        examples += [(offset + start, offset + end) for start, end in spans]
        parts.append(line)
        offset += len(line) + 1
    joined = " ".join(parts)
    instructions = tuple(match.span() for match in _BRACKET.finditer(joined))
    return _Source(joined.casefold(), tuple(examples), instructions), in_example


def _occurrences(text: str, needle: str) -> list[Span]:
    return [match.span() for match in re.finditer(re.escape(needle), text)] if needle else []


def _context_problem(source: _Source, span: Span) -> str | None:
    before, after = source.text[: span[0]], source.text[span[1]:]
    quote = source.text[span[0]:span[1]]
    if _cuts_token(before, quote) or _cuts_token(quote, after):
        return "Câu trích cắt giữa một từ hoặc một con số."
    words = before.split()
    if words and words[-1] in NEGATIONS:
        return f'Câu trích bỏ mất chữ "{words[-1]}" đứng ngay trước.'
    if _within(span, source.examples):
        return "Câu trích nằm trong ví dụ minh họa, không phải yêu cầu của gói thầu."
    if _within(span, source.instructions) and "trích" not in quote:
        return "Câu trích nằm trong lời hướng dẫn điền mẫu, không phải yêu cầu của gói thầu."
    return None


def _cuts_token(left: str, right: str) -> bool:
    joined = left[-2:] + "\0" + right[:2]
    return bool(re.search(r"\w\0\w|\d[.,]\0\d|\d\0[.,]\d", joined))


def _within(span: Span, areas: tuple[Span, ...]) -> bool:
    return any(start <= span[0] and span[1] <= end for start, end in areas)
