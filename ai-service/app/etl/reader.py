"""Đọc PDF có lớp chữ thành danh sách trang. Bảng đọc theo từng ô nên chữ hai cột không trộn vào nhau."""

import logging
import re
import time
from collections.abc import Callable
from concurrent.futures import ThreadPoolExecutor
from io import BytesIO
from pathlib import Path
from statistics import median
from typing import Any

import pdfplumber
from pdfplumber.page import Page as PdfPage
from pdfplumber.utils.exceptions import MalformedPDFException

from app.core.text import text
from app.errors import MissingDocument
from app.clients.smart_reader import SmartReaderClient
from app.etl import ocr, smart_reader
from app.model.document import DocumentPages, ReadPage, UnreadPage, UnreadReason
from app.shared import Page

LOG = logging.getLogger(__name__)
CELL = " | "
# Dòng thụt vào hơn lề trái chừng này điểm là đầu đoạn mới.
INDENT = 15
# A picture over this share of the page means the page is a scan.
SCAN_AREA = 0.5
# A scan with fewer letters than this has no usable text layer, at most a stamp or a page number.
MIN_LETTERS = 100
_BULLET = re.compile(r"^([-+•*]|\(?\w{1,4}[.)])\s")
_HEADING = re.compile(r"^(Phần \d+\w?|Chương [IVX]+|Mục \d+)\. \S")


class DamagedPdf(Exception):
    """The list of pages cannot be read, so no page can."""


def read_pages(path: Path) -> list[Page]:
    """Mỗi đoạn văn và mỗi hàng của bảng nằm trên một dòng, theo thứ tự từ trên xuống."""
    with pdfplumber.open(path) as pdf:
        pages = [Page(page=number, text=_read(page)) for number, page in enumerate(pdf.pages, 1)]
    if not any(page.text for page in pages):
        raise MissingDocument("PDF không có lớp chữ, có thể là bản scan. Hiện chưa đọc được bản scan.")
    return pages


def read_document(
    content: bytes, deadline: float, check_size: Callable[[int], None], vnpt: SmartReaderClient | None = None,
) -> DocumentPages:
    """Reads text pages directly and scanned pages with SmartReader, then tesseract for the scans still missing. Pages that fail are listed, never dropped quietly.

    deadline is a time.monotonic() value. check_size gets the page count before any page is read.
    """
    read: dict[int, ReadPage] = {}
    unread: dict[int, UnreadReason] = {}
    with _open(content) as pdf:
        check_size(len(pdf.pages))
        scans = []
        for number, page in enumerate(pdf.pages, 1):
            if time.monotonic() > deadline:
                raise TimeoutError
            try:
                if _needs_ocr(page):
                    scans.append(page)
                    continue
                read[number] = ReadPage(page=number, text=_read(page), scanned=_is_scan(page))
            except Exception as error:
                # Broken files fail in many ways inside pdfminer. Only the type is logged, never the content.
                LOG.warning("Page %s cannot be read: %s", number, type(error).__name__)
                unread[number] = UnreadReason.DAMAGED
            page.close()
        smart = _read_smart(vnpt, content, scans, deadline) if vnpt and scans else {}
        rest = _read_scans([page for page in scans if page.page_number not in smart], deadline)
        for number, result in [*smart.items(), *rest]:
            if isinstance(result, UnreadReason):
                unread[number] = result
            else:
                read[number] = ReadPage(page=number, text=result, scanned=True)
        return DocumentPages(
            page_count=len(pdf.pages),
            pages=[read[number] for number in sorted(read)],
            unread_pages=[UnreadPage(page=number, reason=unread[number], detail=text(f"page.{unread[number]}"))
                          for number in sorted(unread)],
        )


def _open(content: bytes) -> pdfplumber.PDF:
    """Lists the pages right away. A damaged list fails there, and would fail again when the file is closed."""
    pdf = pdfplumber.open(BytesIO(content))
    try:
        len(pdf.pages)
    except (MalformedPDFException, IndexError, TypeError) as error:
        raise DamagedPdf from error
    return pdf


def _is_scan(page: PdfPage) -> bool:
    """Also true for a scan that already has a hidden text layer, since another OCR tool wrote that text."""
    pictures = sum(image["width"] * image["height"] for image in page.images)
    return pictures >= SCAN_AREA * page.width * page.height


def _needs_ocr(page: PdfPage) -> bool:
    letters = sum(not char["text"].isspace() for char in page.chars)
    drawn_only = letters == 0 and bool(page.images or page.curves)
    return drawn_only or (letters < MIN_LETTERS and _is_scan(page))


def _read_smart(vnpt: SmartReaderClient, content: bytes, scans: list[PdfPage], deadline: float) -> dict[int, str]:
    numbers = [page.page_number for page in scans]
    texts = {number: _scan_text(blocks, number) for number, blocks in smart_reader.read_scans(vnpt, content, numbers, deadline)}
    LOG.info("SmartReader read %s of %s scanned pages", len(texts), len(scans))
    return texts


def _scan_text(blocks: list[list[str]], number: int) -> str:
    """Same layout as _read_scan, so a page looks alike whichever tool read it."""
    lines = [CELL.join(_join(cell.split("\n")) for cell in cells).strip() for cells in blocks]
    return "\n".join(line for line in lines if line.replace(CELL.strip(), "").strip() and line != str(number))


def _read_scans(pages: list[PdfPage], deadline: float) -> list[tuple[int, str | UnreadReason]]:
    if pages and not ocr.ocr_ready():
        return [(page.page_number, UnreadReason.OCR_NOT_INSTALLED) for page in pages]
    with ThreadPoolExecutor(ocr.WORKERS) as pool:
        return list(pool.map(lambda page: (page.page_number, _read_scan(page, deadline)), pages))


def _read_scan(page: PdfPage, deadline: float) -> str | UnreadReason:
    try:
        scan = ocr.read_scan(page, deadline)
    except TimeoutError:
        return UnreadReason.TIME_LIMIT
    except Exception as error:
        LOG.warning("Scanned page %s cannot be read: %s", page.page_number, type(error).__name__)
        return UnreadReason.DAMAGED
    finally:
        page.close()
    if scan is None:
        return UnreadReason.NOT_LEGIBLE
    rows = [(top, CELL.join(_join(cell.split("\n")) for cell in cells).strip()) for top, cells in scan.rows]
    blocks = [row for row in rows if row[1].replace(CELL.strip(), "").strip()]
    return _in_order(blocks + _paragraphs(scan.lines, page.page_number))


def _read(page: PdfPage) -> str:
    tables = _tables(page)
    cells = [cell for table in tables for cell in table.cells]
    # Lọc theo ô chứ không theo khung bảng: chữ trong bảng mà không thuộc ô nào vẫn phải giữ lại.
    outside = page.filter(lambda o: o["object_type"] != "char" or not any(_inside(o, cell) for cell in cells))
    blocks = [(row.bbox[1], text) for table in tables for row, text in _rows(table)]
    blocks += _paragraphs(outside.extract_text_lines(), page.page_number)
    return _in_order(blocks)


def _in_order(blocks: list[tuple[float, str]]) -> str:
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


def _paragraphs(lines: list[dict[str, Any]], number: int) -> list[tuple[float, str]]:
    """Gộp các dòng bị xuống hàng thành đoạn, để câu trích và ví dụ minh họa không bị cắt giữa chừng."""
    lines = [line for line in lines if line["text"].strip() != str(number)]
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
    """OCR lines carry no letter sizes, so they all count as the same size."""
    return median(char["size"] for char in line["chars"]) if "chars" in line else 0


def _join(lines: list[str]) -> str:
    """Từ bị ngắt sau dấu nối, như "E-" rồi "HSDT", được nối liền lại."""
    return re.sub(r"(?<=\w-)\n(?=\w)", "", "\n".join(line.strip() for line in lines)).replace("\n", " ").strip()
