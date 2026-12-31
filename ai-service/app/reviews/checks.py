"""Phần kiểm bằng code, chạy trước khi tốn một lượt gọi mô hình."""

import re

from app.etl.grounding import as_pages, ungrounded
from app.reviews.schemas import MAX_TEXT, Issue, ReviewRequest
from app.shared import IssueLevel

_GAP = re.compile(r"\[Cần bổ sung:?\s*([^\]]*)\]", re.IGNORECASE)


def check(request: ReviewRequest) -> list[Issue]:
    return [*_false_quotes(request), *_forgotten(request), *_gaps(request)]


def _false_quotes(request: ReviewRequest) -> list[Issue]:
    wrong = ungrounded(request.draft.citations, as_pages(request.context.requirements))
    pages = sorted({citation.page for citation in wrong})
    return [_issue("BLOCKER", f"Câu trích ở trang {page} không có trong yêu cầu.", page) for page in pages]


def _forgotten(request: ReviewRequest) -> list[Issue]:
    """Yêu cầu không được dẫn tới. Yêu cầu còn thiếu dữ liệu cũng phải được dẫn, để người duyệt thấy."""
    issues = []
    for requirement in request.context.requirements:
        same_page = [c for c in request.draft.citations if c.page == requirement.page]
        # Câu trích hợp lệ có thể là một đoạn của câu gốc, nên coi yêu cầu này là nguồn rồi đối chiếu.
        if len(ungrounded(same_page, as_pages([requirement]))) == len(same_page):
            issues.append(_issue("BLOCKER", f"Bản nháp chưa nhắc tới yêu cầu: {requirement.name}", requirement.page))
    return issues


def _gaps(request: ReviewRequest) -> list[Issue]:
    """Chỉ là gợi ý: viết lại cũng không có thêm dữ liệu, phải có người bổ sung."""
    gaps = dict.fromkeys(text.strip() or "chưa ghi rõ" for text in _GAP.findall(request.draft.content))
    return [_issue("SUGGESTION", f"Còn thiếu dữ liệu: {gap}") for gap in gaps]


def _issue(level: IssueLevel, text: str, page: int | None = None) -> Issue:
    return Issue(source="CODE", level=level, text=text[:MAX_TEXT], page=page)
