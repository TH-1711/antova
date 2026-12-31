"""Dọn khoảng trắng canh cột và dòng trống trong file chữ xuất từ PDF: vừa tốn token vừa che mất tiêu đề chương."""

from app.shared import Page


def tidy_pages(pages: list[Page]) -> list[Page]:
    return [Page(page=page.page, text=_tidy(page.text)) for page in pages]


def _tidy(text: str) -> str:
    return "\n".join(" ".join(line.split()) for line in text.split("\n") if line.strip())
