"""HTTP calls to VNPT SmartReader. Which pages can be trusted is decided in app/etl/smart_reader.py."""

from typing import Any

import httpx
from pydantic import BaseModel

from app.config import SmartReaderKeys

BASE_URL = "https://api.idg.vnpt.vn"
UPLOAD = "/file-service/v1/addFile"
READ_TABLES = "/rpa-service/aidigdoc/v1/ocr/scan-table"
SUCCESS = "IDG-00000000"
# Sample values from the VNPT guide. They only use them to search their log.
TRACE = {"token": "antova", "client_session": "00-14-22-01-23-45-1548211589291"}
# One call with a few pages takes 3 to 6 seconds.
CALL_SECONDS = 15


class SmartReaderError(Exception):
    """Never shown to the user, because tesseract takes over. Must not hold keys or document text."""


class Cell(BaseModel):
    text: str = ""
    html: str = ""
    confidence_score: float


class PageReply(BaseModel):
    cells: list[Cell]


class _Reading(BaseModel):
    paragraphs: list[PageReply]


class _Upload(BaseModel):
    hash: str
    fileType: str


class SmartReaderClient:
    def __init__(self, keys: SmartReaderKeys, transport: httpx.BaseTransport | None = None) -> None:
        self._http = httpx.Client(
            base_url=BASE_URL, timeout=httpx.Timeout(CALL_SECONDS, connect=5), transport=transport,
            headers={"Authorization": f"Bearer {keys.access_token}", "Token-id": keys.token_id, "Token-key": keys.token_key},
        )

    def close(self) -> None:
        self._http.close()

    # TODO(DEP-13): ảnh scan không cắt được giá dự thầu hay che số căn cước trước khi gửi. Chỉ dùng cho HSMT,
    # không đưa file năng lực của công ty qua đây.
    def read_tables(self, pdf: bytes) -> list[PageReply]:
        """Uploads one PDF, then reads it. One reply per page as VNPT counts them, which the caller must check."""
        file = _Upload.model_validate(self._send(
            UPLOAD, mac="EGOV-DIGDOC-WEB-API", form={"title": "scan.pdf", "description": "ANTOVA"},
            files={"file": ("scan.pdf", pdf)},
        ))
        # Without details the text of every table is missing.
        body = {**TRACE, "file_hash": file.hash, "file_type": file.fileType, "details": True}
        return _Reading.model_validate(self._send(READ_TABLES, mac="mac-address", json=body)).paragraphs

    def _send(
        self, path: str, mac: str, *, json: dict[str, Any] | None = None, form: dict[str, str] | None = None,
        files: dict[str, tuple[str, bytes]] | None = None,
    ) -> object:
        """A JSON body, or a form with files. Returns the "object" of the reply, which the caller validates.

        Only the status and the VNPT code are kept in an error, since the reply holds document text.
        """
        try:
            response = self._http.post(path, headers={"mac-address": mac}, json=json, data=form, files=files)
            reply = response.json()
        except httpx.HTTPError as error:
            raise SmartReaderError(type(error).__name__) from error
        except ValueError:
            raise SmartReaderError(f"status {response.status_code}, not JSON") from None
        code = reply.get("message") if isinstance(reply, dict) else None
        if response.is_error or code != SUCCESS:
            raise SmartReaderError(f"status {response.status_code}, code {str(code)[:40]}")
        return reply.get("object")
