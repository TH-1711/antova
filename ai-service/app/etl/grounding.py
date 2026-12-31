"""Đối chiếu câu trích với đúng trang nguồn. Mô hình bịa câu trích thì cả lần chạy là lỗi."""

from collections import defaultdict
from collections.abc import Iterable

from app.errors import ModelError
from app.etl.evidence import is_quoted, normalize
from app.shared import Citation, Page, SourcedRequirement


def as_pages(requirements: Iterable[SourcedRequirement]) -> list[Page]:
    """Câu trích của yêu cầu đã được đối chiếu ở lần trích, nên dùng làm nguồn được."""
    return [Page(page=r.page, text=r.quote) for r in requirements]


def require_grounded(citations: Iterable[Citation], sources: Iterable[Page]) -> None:
    if ungrounded(citations, sources):
        raise ModelError("AI đưa ra câu trích không có trong hồ sơ. Vui lòng chạy lại.")


def ungrounded(citations: Iterable[Citation], sources: Iterable[Page]) -> list[Citation]:
    """Các câu trích không có ở đúng trang đã ghi, hoặc bị cắt mất nghĩa."""
    texts: dict[int, list[str]] = defaultdict(list)
    for source in sources:
        texts[source.page].append(normalize(source.text))
    return [c for c in citations if not any(is_quoted(text, c.quote) for text in texts[c.page])]
