"""Đối chiếu câu trích với đúng trang nguồn. Mô hình bịa câu trích thì cả lần chạy là lỗi."""

import unicodedata
from collections import defaultdict
from collections.abc import Iterable

from app.errors import ModelError
from app.llm.masking import mask
from app.shared import Citation, Page, SourcedRequirement


def as_pages(requirements: Iterable[SourcedRequirement]) -> list[Page]:
    """Câu trích của yêu cầu đã được đối chiếu ở lần trích, nên dùng làm nguồn được."""
    return [Page(page=r.page, text=r.quote) for r in requirements]


def require_grounded(citations: Iterable[Citation], sources: Iterable[Page]) -> None:
    if ungrounded(citations, sources):
        raise ModelError("AI đưa ra câu trích không có trong hồ sơ. Vui lòng chạy lại.")


def ungrounded(citations: Iterable[Citation], sources: Iterable[Page]) -> list[Citation]:
    """Các câu trích không có ở đúng trang đã ghi."""
    texts: dict[int, list[str]] = defaultdict(list)
    for source in sources:
        texts[source.page].append(_normalize(source.text))
    return [citation for citation in citations if not _is_in(citation.quote, texts[citation.page])]


def _is_in(quote: str, texts: list[str]) -> bool:
    needle = _normalize(quote)
    return bool(needle) and any(needle in text for text in texts)


def _normalize(text: str) -> str:
    """Mô hình chỉ thấy bản đã che, và hay gộp dòng, nên so sau khi che và gộp khoảng trắng."""
    return " ".join(unicodedata.normalize("NFC", mask(text)).casefold().split())
