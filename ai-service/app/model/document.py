"""What comes back from reading a PDF."""

from enum import StrEnum

from pydantic import Field

from app.core.text import text
from app.errors import AiError
from app.shared import ApiModel, Page


class UnreadReason(StrEnum):
    OCR_NOT_INSTALLED = "OCR_NOT_INSTALLED"
    TIME_LIMIT = "TIME_LIMIT"
    NOT_LEGIBLE = "NOT_LEGIBLE"
    DAMAGED = "DAMAGED"


class UnreadPage(ApiModel):
    """A page we could not read. The user must be told, because its requirements are missing."""

    page: int = Field(gt=0)
    reason: UnreadReason
    detail: str


class ReadPage(Page):
    """Same shape as the pages of a requirement extraction, but always says whether it is a scan."""

    scanned: bool = False


class DocumentPages(ApiModel):
    page_count: int
    pages: list[ReadPage]
    unread_pages: list[UnreadPage]


class DocumentErrorCode(StrEnum):
    NOT_A_PDF = "NOT_A_PDF"
    PASSWORD_REQUIRED = "PASSWORD_REQUIRED"
    FILE_TOO_LARGE = "FILE_TOO_LARGE"
    TOO_MANY_PAGES = "TOO_MANY_PAGES"
    NO_READABLE_PAGE = "NO_READABLE_PAGE"
    READING_TIMEOUT = "READING_TIMEOUT"


HTTP_STATUS = {DocumentErrorCode.FILE_TOO_LARGE: 413, DocumentErrorCode.READING_TIMEOUT: 504}


class DocumentError(AiError):
    """The whole file is refused. The code is for programs, the message is for the user."""

    def __init__(
        self, code: DocumentErrorCode, *, limit: int | None = None, pages: int | None = None, reason: str | None = None,
    ) -> None:
        super().__init__(text(f"document.{code}", limit=limit, pages=pages, reason=reason))
        self.code = code
        self.status = HTTP_STATUS.get(code, 422)
