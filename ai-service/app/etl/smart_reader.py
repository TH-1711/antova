"""Reads scanned pages with VNPT SmartReader. Pages it cannot be trusted with are left out, tesseract reads those."""

import logging
import time
from collections.abc import Iterator
from concurrent.futures import ThreadPoolExecutor, as_completed
from io import BytesIO
from itertools import batched

import pypdfium2 as pdfium

from app.clients.smart_reader import PageReply, SmartReaderClient, SmartReaderError
from app.etl.html_table import table_rows
# pdfium crashes when two threads use it at once, so tesseract and this file share one lock.
from app.etl.ocr import _PDF_LOCK

LOG = logging.getLogger(__name__)
# Measured: from 9 pages on, one call returns the first 8 and still reports success.
BATCH_PAGES = 5
WORKERS = 4
# A batch takes 3 to 6 seconds. Tesseract needs what is left of the 48 seconds.
TOTAL_SECONDS = 25
MAX_FAILURES = 2
# Measured: normal and sideways pages score 0.98 or more, an upside-down page of nonsense words 0.83.
MIN_CONFIDENCE = 0.9
# Stands in for the text of a table, which is in the html field.
PLACEHOLDER = "Not available, please check"

# From top to bottom. A paragraph has one cell, a table row has one per column.
Blocks = list[list[str]]


def read_scans(
    client: SmartReaderClient, content: bytes, numbers: list[int], deadline: float,
) -> Iterator[tuple[int, Blocks]]:
    """Yields only the pages read well, in any order. Never raises, and stops early when VNPT is down or slow."""
    left = min(TOTAL_SECONDS, deadline - time.monotonic())
    pool = ThreadPoolExecutor(WORKERS)
    calls = [pool.submit(_read_batch, client, content, batch) for batch in batched(numbers, BATCH_PAGES)]
    failures = 0
    try:
        for call in as_completed(calls, timeout=max(left, 0)):
            try:
                yield from call.result()
            except Exception as error:
                # Other errors may quote the document, so only their type is logged.
                known = isinstance(error, SmartReaderError)
                LOG.warning("SmartReader failed: %s", error if known else type(error).__name__)
                failures += 1
                if failures == MAX_FAILURES:
                    break
    except TimeoutError:
        LOG.warning("SmartReader did not finish in %.0f seconds", left)
    finally:
        pool.shutdown(wait=False, cancel_futures=True)


def _read_batch(client: SmartReaderClient, content: bytes, numbers: tuple[int, ...]) -> list[tuple[int, Blocks]]:
    pages = client.read_tables(_take_pages(content, numbers))
    if len(pages) != len(numbers):
        raise SmartReaderError(f"sent {len(numbers)} pages, got {len(pages)}")
    found = ((number, _blocks(page)) for number, page in zip(numbers, pages, strict=True))
    return [(number, blocks) for number, blocks in found if blocks]


def _take_pages(content: bytes, numbers: tuple[int, ...]) -> bytes:
    """Only the scanned pages leave this machine, not the whole file."""
    try:
        with _PDF_LOCK, pdfium.PdfDocument(content) as source, pdfium.PdfDocument.new() as part:
            part.import_pages(source, [number - 1 for number in numbers])
            data = BytesIO()
            part.save(data)
            return data.getvalue()
    except pdfium.PdfiumError as error:
        raise SmartReaderError("cannot cut out the scanned pages") from error


def _blocks(page: PageReply) -> Blocks | None:
    """None when the page is empty, unsure, or has a table without its content."""
    blocks: Blocks = []
    letters = trusted = 0.0
    for cell in page.cells:
        if not cell.html and cell.text.startswith(PLACEHOLDER):
            return None
        rows = table_rows(cell.html) if cell.html else [[cell.text]]
        size = sum(len(value) for row in rows for value in row)
        letters += size
        trusted += size * cell.confidence_score
        blocks += rows
    return blocks if letters and trusted / letters >= MIN_CONFIDENCE else None
