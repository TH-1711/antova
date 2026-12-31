"""Đọc PDF bằng Docling, cho file mà pdfplumber đọc bảng không tốt. Chậm hơn và lần đầu phải tải mô hình."""

from collections import defaultdict
from pathlib import Path
from typing import Any

from app.errors import MissingDocument
from app.etl.reader import CELL
from app.shared import Page


def read_pages(path: Path) -> list[Page]:
    """Cùng dạng với app.etl.reader: mỗi đoạn văn, mỗi hàng của bảng nằm trên một dòng."""
    # Nạp trong hàm vì Docling kéo theo torch, làm chậm lúc khởi động dịch vụ.
    from docling.datamodel.base_models import InputFormat
    from docling.datamodel.pipeline_options import PdfPipelineOptions
    from docling.document_converter import DocumentConverter, PdfFormatOption

    options = PdfPipelineOptions(do_ocr=False, do_table_structure=True)
    converter = DocumentConverter(format_options={InputFormat.PDF: PdfFormatOption(pipeline_options=options)})
    document = converter.convert(path).document
    lines: dict[int, list[str]] = defaultdict(list)
    for item, _ in document.iterate_items():
        if item.prov:
            lines[item.prov[0].page_no] += _lines(item)
    if not lines:
        raise MissingDocument("PDF không có lớp chữ, có thể là bản scan. Hiện chưa đọc được bản scan.")
    return [Page(page=number, text="\n".join(lines[number])) for number in sorted(document.pages)]


def _lines(item: Any) -> list[str]:
    if hasattr(item, "data") and hasattr(item.data, "grid"):
        return [_row(row) for row in item.data.grid]
    text = " ".join(getattr(item, "text", "").split())
    # Docling tách dấu đầu dòng ra khỏi chữ, phải ghép lại để nhận ra ý mới.
    marker = getattr(item, "marker", "")
    return [f"{marker} {text}".strip()] if text else []


def _row(cells: list[Any]) -> str:
    """Ô gộp nhiều cột được Docling lặp lại ở từng cột, chỉ giữ lần đầu."""
    texts, previous = [], None
    for cell in cells:
        area = (cell.start_row_offset_idx, cell.start_col_offset_idx)
        texts.append("" if area == previous else " ".join(cell.text.split()))
        previous = area
    return CELL.join(texts).strip()
