"""Reads scanned pages with the tesseract command. Each table cell is read on its own, so columns never mix."""

import csv
import io
import os
import re
import shutil
import subprocess
import threading
import time
from collections.abc import Iterator
from dataclasses import dataclass
from itertools import groupby
from math import sqrt
from typing import Any

from PIL import Image, ImageDraw, ImageOps
from pdfplumber.page import Page as PdfPage

LANGUAGE = "vie"
# On a real scanned chapter, 200 made fewer mistakes than 150, 220, 250, 300 and 400.
DPI = 200
# Keeps a huge drawing sheet from filling the memory.
MAX_PIXELS = 20_000_000
# Tesseract runs at the same time across all requests, one processor each.
WORKERS = min(6, os.cpu_count() or 1)
# Measured: upright pages score 80 to 84, the same page sideways or upside down 26 to 37.
MIN_CONFIDENCE = 60
DARK = 160
MARGIN = 20

Box = tuple[int, int, int, int]
_SLOTS = threading.BoundedSemaphore(WORKERS)
# pdfium crashes when two threads use it at once.
_PDF_LOCK = threading.Lock()


@dataclass(frozen=True)
class ScanText:
    """Positions are in PDF points, like the rest of pdfplumber."""

    rows: list[tuple[float, list[str]]]
    lines: list[dict[str, Any]]


@dataclass(frozen=True)
class _Word:
    text: str
    box: Box
    line: tuple[str, ...]
    confidence: float


def ocr_ready() -> bool:
    """False when the command or its Vietnamese data is missing."""
    if not shutil.which("tesseract"):
        return False
    try:
        listing = subprocess.run(["tesseract", "--list-langs"], capture_output=True, text=True, timeout=10)
    except subprocess.TimeoutExpired:
        return False
    return LANGUAGE in listing.stdout.split()


def read_scan(page: PdfPage, deadline: float) -> ScanText | None:
    """None when the page is not legible. Raises TimeoutError at the deadline, a time.monotonic() value."""
    with _PDF_LOCK:
        image, scale = _render(page)
        rows = _table_rows(page, image, scale)
    outside, words, cells_read = image.copy(), [], []
    for row in rows:
        cells = []
        for box in row:
            found = _read(image.crop(_shrink(box)), deadline) if box else []
            cells.append("\n".join(_text(line) for line in _lines(found)))
            words += found
            if box:
                ImageDraw.Draw(outside).rectangle(box, fill=255)
        cells_read.append((min(box[1] for box in row if box) / scale, cells))
    rest = _read(outside, deadline)
    if not _is_legible(words + rest):
        return None
    return ScanText(cells_read, [_as_pdf_line(line, scale) for line in _lines(rest)])


def _render(page: PdfPage) -> tuple[Image.Image, float]:
    scale = min(DPI / 72, sqrt(MAX_PIXELS / float(page.width * page.height)))
    return page.to_image(resolution=scale * 72).original.convert("L"), scale


def _table_rows(page: PdfPage, image: Image.Image, scale: float) -> list[list[Box | None]]:
    """Finds ruled lines in the picture, then lets pdfplumber build the cells from them."""
    ink = image.point(lambda value: 0 if value < DARK else 255)
    across = [_edge("h", x0, y, x1, y, scale) for y, x0, x1 in _dark_runs(ink, int(DPI * 0.4))]
    turned = ink.transpose(Image.Transpose.TRANSPOSE)
    down = [_edge("v", x, y0, x, y1, scale) for x, y0, y1 in _dark_runs(turned, int(DPI * 0.2))]
    if not across or not down:
        return []
    tables = page.find_tables({
        "vertical_strategy": "explicit", "explicit_vertical_lines": down,
        "horizontal_strategy": "explicit", "explicit_horizontal_lines": across,
        "snap_tolerance": 4, "join_tolerance": 4, "intersection_tolerance": 4,
    })
    rows = [[cell and _to_pixels(cell, scale) for cell in row.cells] for table in tables for row in table.rows]
    return [row for row in rows if any(row)]


def _dark_runs(image: Image.Image, shortest: int) -> Iterator[tuple[int, int, int]]:
    """Every unbroken dark stretch of a pixel row: row, start, end. Letters are too small to match."""
    data, width, pattern = image.tobytes(), image.width, re.compile(b"\x00{%d,}" % shortest)
    for y in range(image.height):
        for match in pattern.finditer(data, y * width, (y + 1) * width):
            yield y, match.start() - y * width, match.end() - y * width


def _edge(orientation: str, x0: int, top: int, x1: int, bottom: int, scale: float) -> dict[str, Any]:
    return {
        "object_type": "line", "orientation": orientation, "x0": x0 / scale, "x1": x1 / scale,
        "top": top / scale, "bottom": bottom / scale, "doctop": top / scale,
        "width": (x1 - x0) / scale, "height": (bottom - top) / scale,
    }


def _to_pixels(box: tuple[float, float, float, float], scale: float) -> Box:
    x0, top, x1, bottom = (round(value * scale) for value in box)
    return x0, top, x1, bottom


def _shrink(box: Box, by: int = 5) -> Box:
    """Leaves the ruled lines out of the picture of a cell."""
    return box[0] + by, box[1] + by, max(box[2] - by, box[0] + by + 1), max(box[3] - by, box[1] + by + 1)


def _read(image: Image.Image, deadline: float) -> list[_Word]:
    area = ImageOps.invert(image).point(lambda value: 255 if value > 255 - DARK else 0).getbbox()
    if not area:
        return []
    # A small "5.1" alone in a tall cell is misread, so only the inked part is sent.
    block = ImageOps.expand(image.crop(area), MARGIN, fill=255)
    picture = io.BytesIO()
    block.save(picture, "PNG", compress_level=1)
    with _SLOTS:
        left = deadline - time.monotonic()
        if left <= 0:
            raise TimeoutError
        try:
            result = subprocess.run(
                ["tesseract", "-", "-", "-l", LANGUAGE, "--psm", "6", "--dpi", str(DPI), "tsv"],
                input=picture.getvalue(), capture_output=True, check=True, timeout=left,
                env={**os.environ, "OMP_THREAD_LIMIT": "1"},
            )
        except subprocess.TimeoutExpired as error:
            raise TimeoutError from error
    return _words(result.stdout.decode("utf-8"), block, (area[0] - MARGIN, area[1] - MARGIN))


def _words(table: str, block: Image.Image, origin: tuple[int, int]) -> list[_Word]:
    words = []
    for row in csv.DictReader(io.StringIO(table), delimiter="\t", quoting=csv.QUOTE_NONE):
        if row["level"] != "5" or not row["text"].strip():
            continue
        x, y, width, height = (int(row[name]) for name in ("left", "top", "width", "height"))
        words.append(_Word(
            text=_restore_sign(row["text"].strip(), block, (x, y, x + width, y + height)),
            box=(x + origin[0], y + origin[1], x + width + origin[0], y + height + origin[1]),
            line=(row["block_num"], row["par_num"], row["line_num"]),
            confidence=float(row["conf"]),
        ))
    return words


def _restore_sign(word: str, image: Image.Image, box: Box) -> str:
    """The Vietnamese data has no ≤ or ≥, so both come back as < or >. The bar below the sign tells them apart."""
    if word[0] not in "<>" or word[1:2] == "=":
        return word
    ink = image.crop(box).point(lambda value: 0 if value < DARK else 255)
    if len(word) > 1:
        # In "≥201" only the part before the first gap is the sign.
        gaps = (x for x in range(3, ink.width) if ink.crop((x, 0, x + 1, ink.height)).getextrema()[0])
        ink = ink.crop((0, 0, next(gaps, ink.width), ink.height))
    if any(y > ink.height / 2 for y, _, _ in _dark_runs(ink, int(ink.width * 0.8))):
        return ("≤" if word[0] == "<" else "≥") + word[1:]
    return word


def _lines(words: list[_Word]) -> list[list[_Word]]:
    return [list(line) for _, line in groupby(words, key=lambda word: word.line)]


def _text(line: list[_Word]) -> str:
    return " ".join(word.text for word in line)


def _as_pdf_line(line: list[_Word], scale: float) -> dict[str, Any]:
    return {
        "text": _text(line), "x0": min(word.box[0] for word in line) / scale,
        "top": min(word.box[1] for word in line) / scale, "bottom": max(word.box[3] for word in line) / scale,
    }


def _is_legible(words: list[_Word]) -> bool:
    letters = sum(len(word.text) for word in words)
    return letters > 0 and sum(word.confidence * len(word.text) for word in words) / letters >= MIN_CONFIDENCE
