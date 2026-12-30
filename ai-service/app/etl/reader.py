"""Đọc PDF có lớp chữ thành danh sách trang. Bảng đọc theo từng ô nên chữ hai cột không trộn vào nhau."""

import re
from pathlib import Path
from statistics import median
from typing import Any

import pdfplumber
from pdfplumber.page import Page as PdfPage

from app.errors import MissingDocument
from app.shared import Page

CELL = " | "
# Dòng thụt vào hơn lề trái chừng này điểm là đầu đoạn mới.
INDENT = 15
_BULLET = re.compile(r"^([-+•*]|\(?\w{1,4}[.)])\s")
_HEADING = re.compile(r"^(Phần \d+\w?|Chương [IVX]+|Mục \d+)\. \S")


def read_pages(path: Path) -> list[Page]:
    """Mỗi đoạn văn và mỗi hàng của bảng nằm trên một dòng, theo thứ tự từ trên xuống."""
    with pdfplumber.open(path) as pdf:
        pages = [Page(page=number, text=_read(page)) for number, page in enumerate(pdf.pages, 1)]
    if not any(page.text for page in pages):
        raise MissingDocument("PDF không có lớp chữ, có thể là bản scan. Hiện chưa đọc được bản scan.")
    return pages


def _read(page: PdfPage) -> str:
    tables = _tables(page)
    cells = [cell for table in tables for cell in table.cells]
    # Lọc theo ô chứ không theo khung bảng: chữ trong bảng mà không thuộc ô nào vẫn phải giữ lại.
    outside = page.filter(lambda o: o["object_type"] != "char" or not any(_inside(o, cell) for cell in cells))
    blocks = [(row.bbox[1], text) for table in tables for row, text in _rows(table)]
    blocks += _paragraphs(outside, page.page_number)
    return "\n".join(text for _, text in sorted(blocks, key=lambda block: block[0]))


def _is_shading(item: dict[str, Any]) -> bool:
    """Chữ tô nền là các ô chữ nhật đặc, trông giống khung bảng. Đường kẻ bảng thì mảnh hoặc có viền."""
    return item["object_type"] == "rect" and not item["stroke"] and min(item["width"], item["height"]) > 3


def _tables(page: PdfPage) -> list[Any]:
    page = page.filter(lambda item: not _is_shading(item))
    vertical = [edge for edge in page.edges if edge["orientation"] == "v"]
    if not vertical:
        # Chỉ có kẻ ngang thì là gạch chân, không phải bảng.
        return []
    # Hàng bị ngắt sang trang khác không có đường kẻ ở chỗ ngắt, nên phải thêm mép trên và mép dưới của bảng.
    borders = [min(edge["top"] for edge in vertical), max(edge["bottom"] for edge in vertical)]
    return page.find_tables({"explicit_horizontal_lines": borders})


def _inside(char: dict[str, Any], box: tuple[float, float, float, float]) -> bool:
    x, y = (char["x0"] + char["x1"]) / 2, (char["top"] + char["bottom"]) / 2
    return box[0] <= x <= box[2] and box[1] <= y <= box[3]


def _rows(table: Any) -> list[tuple[Any, str]]:
    rows = []
    for row, cells in zip(table.rows, table.extract(), strict=True):
        text = CELL.join(_join((cell or "").split("\n")) for cell in cells)
        if text.replace(CELL.strip(), "").strip():
            rows.append((row, text.strip()))
    return rows


def _paragraphs(page: PdfPage, number: int) -> list[tuple[float, str]]:
    """Gộp các dòng bị xuống hàng thành đoạn, để câu trích và ví dụ minh họa không bị cắt giữa chừng."""
    lines = [line for line in page.extract_text_lines() if line["text"].strip() != str(number)]
    if not lines:
        return []
    left = min(line["x0"] for line in lines)
    groups: list[tuple[float, list[str]]] = []
    previous = None
    for line in lines:
        if previous is None or _starts_paragraph(line, previous, left):
            groups.append((line["top"], []))
        groups[-1][1].append(line["text"])
        previous = line
    return [(top, _join(texts)) for top, texts in groups]


def _starts_paragraph(line: dict[str, Any], previous: dict[str, Any], left: float) -> bool:
    """Thụt đầu dòng, có gạch đầu dòng, cách xa dòng trên, hoặc đổi cỡ chữ như chú thích cuối trang."""
    indented = line["x0"] > left + INDENT or bool(_BULLET.match(line["text"]) or _HEADING.match(line["text"]))
    far = line["top"] - previous["bottom"] > line["bottom"] - line["top"]
    resized = abs(_font_size(line) - _font_size(previous)) > 2
    return indented or far or resized


def _font_size(line: dict[str, Any]) -> float:
    return median(char["size"] for char in line["chars"])


def _join(lines: list[str]) -> str:
    """Từ bị ngắt sau dấu nối, như "E-" rồi "HSDT", được nối liền lại."""
    return re.sub(r"(?<=\w-)\n(?=\w)", "", "\n".join(line.strip() for line in lines)).replace("\n", " ").strip()
