"""Turns the bytes of a PDF into pages, within the limits the backend can wait for."""

import logging
import time
from concurrent.futures import ThreadPoolExecutor

from pdfminer.pdfdocument import PDFPasswordIncorrect
from pdfplumber.utils.exceptions import PdfminerException

from app.core.text import text
from app.clients.smart_reader import SmartReaderClient
from app.etl.reader import DamagedPdf, read_document
from app.model.document import DocumentError, DocumentErrorCode, DocumentPages, UnreadReason

LOG = logging.getLogger(__name__)
MAX_MEGABYTES = 30
MAX_BYTES = MAX_MEGABYTES * 1024 * 1024
MAX_PAGES = 300
# The backend waits 60 seconds. Scans stop first, so the pages already read can still be returned.
READ_SECONDS = 48
ANSWER_SECONDS = 55
# The PDF header may come after a few stray bytes.
HEADER_BYTES = 1024


def read_pdf(content: bytes, smart_reader: SmartReaderClient | None = None) -> DocumentPages:
    if len(content) > MAX_BYTES:
        raise DocumentError(DocumentErrorCode.FILE_TOO_LARGE, limit=MAX_MEGABYTES)
    if b"%PDF-" not in content[:HEADER_BYTES]:
        raise DocumentError(DocumentErrorCode.NOT_A_PDF)
    started = time.monotonic()
    # One heavy page cannot be interrupted, so it runs aside and the answer leaves on time anyway.
    pool = ThreadPoolExecutor(1)
    try:
        reading = pool.submit(read_document, content, started + READ_SECONDS, _check_pages, smart_reader)
        result = reading.result(ANSWER_SECONDS)
    except TimeoutError as error:
        raise DocumentError(DocumentErrorCode.READING_TIMEOUT) from error
    except PdfminerException as error:
        locked = bool(error.args) and isinstance(error.args[0], PDFPasswordIncorrect)
        code = DocumentErrorCode.PASSWORD_REQUIRED if locked else DocumentErrorCode.NOT_A_PDF
        raise DocumentError(code) from error
    except DamagedPdf as error:
        raise DocumentError(DocumentErrorCode.NOT_A_PDF) from error
    finally:
        pool.shutdown(wait=False, cancel_futures=True)
    _require_text(result)
    LOG.info("%s pages, %s scanned, %s unread, %.1f seconds", result.page_count,
             sum(page.scanned for page in result.pages), len(result.unread_pages), time.monotonic() - started)
    return result


def _check_pages(count: int) -> None:
    if count > MAX_PAGES:
        raise DocumentError(DocumentErrorCode.TOO_MANY_PAGES, pages=count, limit=MAX_PAGES)


def _require_text(result: DocumentPages) -> None:
    """A file with nothing readable is an error, not an empty success."""
    if any(page.text.strip() for page in result.pages):
        return
    reasons = [page.reason for page in result.unread_pages]
    if UnreadReason.TIME_LIMIT in reasons:
        raise DocumentError(DocumentErrorCode.READING_TIMEOUT)
    reason = text(f"page.{reasons[0]}") if reasons else text("page.EMPTY")
    raise DocumentError(DocumentErrorCode.NO_READABLE_PAGE, reason=reason)
