"""Đối chiếu từng câu trích với trang nguồn. Câu sai chỉ bị giữ lại để người xem, không làm hỏng cả lần chạy."""

import re
import unicodedata
from dataclasses import dataclass

from app.llm.masking import find_quote
from app.shared import Page

# Câu trích ngắn hơn mức này thì chỗ nào cũng có, không chứng minh được gì.
MIN_QUOTE = 8
# Từ phủ định một chữ. Kho kiến thức dùng để giữ lại từ đứng ngay trước một điều khoản.
NEGATIONS = {"không", "chưa", "chẳng", "trừ"}
# Phủ định đứng ngay trước câu trích, kể cả dạng nhiều chữ như "không được phép", "không bắt buộc phải".
_NEGATION = re.compile(
    r"(?<!\S)(?:(?:không|chưa|chẳng)(?: (?:được|phải|cần|phép|bắt buộc|nhất thiết|yêu cầu|thiết)){0,3}|trừ|miễn)\s*$"
)
# Đứng ngay sau thì phải có "là", "thì" hoặc dấu hai chấm, để dòng kế bên không bị tính là phủ định.
_WAIVER = re.compile(r"^(?: là| thì| ?:) không (?:bắt buộc|áp dụng|yêu cầu|cần thiết)")

_INLINE_EXAMPLE = re.compile(r"\((?:ví|Ví) dụ[^)]*\)?|Ví dụ.*$")
_NUMBERED_EXAMPLE = re.compile(r"^\W*Ví dụ \d+\s*:")
# Ví dụ có đánh số kéo dài qua nhiều đoạn, tới khi sang ghi chú, đề mục hoặc ý khác.
_AFTER_EXAMPLE = re.compile(r"^(\(\d+\)|Mục \d|Chương [IVX]|Phần \d|\d+\.\d|- (?!Ví dụ))")
_BRACKET = re.compile(r"\[[^\]]*\]?")
# Mô hình hay rút gọn câu trích dài bằng dấu ba chấm, có khi đặt trong ngoặc.
_ELLIPSIS = re.compile(r"\s*[\[(]?\s*(?:\.{3,}|…)\s*[\])]?\s*")
# Hai đoạn của một câu trích rút gọn phải gần nhau, để không ghép tên yêu cầu này với con số của yêu cầu khác.
MAX_GAP = 200

Span = tuple[int, int]
# Một chỗ tìm thấy câu trích: một khoảng, hoặc nhiều khoảng nối tiếp khi câu trích bị rút gọn.
Match = tuple[Span, ...]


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
        if len(normalize(quote)) < MIN_QUOTE:
            return "Câu trích quá ngắn, không đủ làm căn cứ."
        source = self._sources.get(page)
        found = _matches(source.text, quote) if source else []
        if not source or not found:
            others = [n for n in self.pages_with(quote) if n != page]
            hint = f" Câu này nằm ở trang {', '.join(map(str, others))}." if others else ""
            return f"Không thấy câu trích ở trang {page}.{hint}"
        problems = [_match_problem(source, match) for match in found]
        return None if None in problems else problems[0]

    def pages_with(self, quote: str) -> list[int]:
        """Mọi trang có câu trích ở ngữ cảnh dùng được."""
        return [
            number for number, source in self._sources.items()
            if any(_match_problem(source, match) is None for match in _matches(source.text, quote))
        ]


def is_quoted(text: str, quote: str) -> bool:
    """True when the quote appears in the normalized text at least once without being cut."""
    return any(_cut_problem(text, span) is None for span in find_quote(text, normalize(quote)))


def normalize(text: str) -> str:
    """Mô hình hay gộp dòng, nên so sau khi gộp khoảng trắng. Chỗ đã che do find_quote lo."""
    return _collapse(text).casefold()


def _collapse(text: str) -> str:
    return " ".join(unicodedata.normalize("NFC", text).split())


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
        examples += [(offset + start, offset + end) for start, end in _folded(line, spans)]
        parts.append(line)
        offset += len(line.casefold()) + 1
    joined = " ".join(parts)
    instructions = tuple(_folded(joined, [match.span() for match in _BRACKET.finditer(joined)]))
    return _Source(joined.casefold(), tuple(examples), instructions), in_example


def _matches(text: str, quote: str) -> list[Match]:
    """Every place the quote is found. A quote shortened with an ellipsis is found part by part, in order."""
    whole = [(span,) for span in find_quote(text, normalize(quote))]
    parts = [part for part in map(normalize, _ELLIPSIS.split(quote)) if part]
    # Dấu chấm dẫn dòng có sẵn trong tài liệu thì đã khớp nguyên văn ở trên.
    if whole or not parts or any(len(part) < MIN_QUOTE for part in parts):
        return whole
    return [match for first in find_quote(text, parts[0]) if (match := _follow(text, first, parts[1:]))]


def _follow(text: str, first: Span, rest: list[str]) -> Match | None:
    """The first part followed by each later part, every one starting within MAX_GAP of the part before it."""
    spans = [first]
    for part in rest:
        end = spans[-1][1]
        near = [span for span in find_quote(text, part) if end <= span[0] <= end + MAX_GAP]
        if not near:
            return None
        spans.append(near[0])
    return tuple(spans)


def _match_problem(source: _Source, match: Match) -> str | None:
    return next((problem for span in match if (problem := _context_problem(source, span))), None)


def _folded(text: str, spans: list[Span]) -> list[Span]:
    """The same places in text.casefold(), which is longer when a letter such as the ligature fi becomes two."""
    if len(text.casefold()) == len(text):
        return spans
    return [(len(text[:start].casefold()), len(text[:end].casefold())) for start, end in spans]


def _cut_problem(text: str, span: Span) -> str | None:
    """A quote that starts or ends in the middle of a word, a number or a negation changes the meaning."""
    before, quote, after = text[: span[0]], text[span[0]:span[1]], text[span[1]:]
    if _cuts_token(before, quote) or _cuts_token(quote, after):
        return "Câu trích cắt giữa một từ hoặc một con số."
    negation = _NEGATION.search(before)
    if negation:
        return f'Câu trích bỏ mất chữ "{negation[0].strip()}" đứng ngay trước.'
    waiver = _WAIVER.match(after)
    if waiver:
        return f'Câu trích bỏ mất đoạn "{waiver[0].strip(" :")}" đứng ngay sau.'
    return None


def _context_problem(source: _Source, span: Span) -> str | None:
    problem = _cut_problem(source.text, span)
    if problem:
        return problem
    if _within(span, source.examples):
        return "Câu trích nằm trong ví dụ minh họa, không phải yêu cầu của gói thầu."
    if _within(span, source.instructions) and "trích" not in source.text[span[0]:span[1]]:
        return "Câu trích nằm trong lời hướng dẫn điền mẫu, không phải yêu cầu của gói thầu."
    return None


def _cuts_token(left: str, right: str) -> bool:
    joined = left[-2:] + "\0" + right[:2]
    return bool(re.search(r"\w\0\w|\d[.,]\0\d|\d\0[.,]\d", joined))


def _within(span: Span, areas: tuple[Span, ...]) -> bool:
    return any(start <= span[0] and span[1] <= end for start, end in areas)
