"""VNPT SmartReader: tải file lên lấy mã hash, rồi số hóa hoặc bóc tách theo hash đó."""

from dataclasses import dataclass
from enum import StrEnum
from typing import Any

from app.config import IdgKeys
from app.errors import ExternalError
from app.vnpt.transport import UNREADABLE, VnptHttp, idg_headers

BASE_URL = "https://api.idg.vnpt.vn"
OCR = "/rpa-service/aidigdoc/v1/ocr"
# Tài liệu Word ghi scan_table, Postman ghi scan-table. Theo Postman.
ASYNC_OCR = "/rpa-service/aidigdoc/v1/integration/ocr/scan-table"
SUCCESS = "IDG-00000000"
# Giá trị mẫu trong tài liệu VNPT, chỉ để họ tra log.
TRACE = {"token": "antova", "client_session": "00-14-22-01-23-45-1548211589291"}


class DocumentKind(StrEnum):
    BIRTH_CERTIFICATE = f"{OCR}/giay-khai-sinh"
    MARRIAGE_CERTIFICATE = f"{OCR}/giay-dang-ky-ket-hon"
    HOUSEHOLD_BUSINESS = f"{OCR}/dang-ky-ho-kinh-doanh"
    BUSINESS_LICENSE = f"{OCR}/dang-ky-kinh-doanh"
    VAT_INVOICE = f"{OCR}/hoa-don-gtgt"
    ADMIN_DOCUMENT = "/rpa-service/aidigdoc/v2/ocr/van-ban-hanh-chinh"


@dataclass(frozen=True)
class UploadedFile:
    hash: str
    file_type: str


class SmartReader:
    def __init__(self, keys: IdgKeys, http: VnptHttp) -> None:
        self._headers = idg_headers(keys.access_token, keys.token_id, keys.token_key)
        self._http = http

    def close(self) -> None:
        self._http.close()

    def upload(self, filename: str, content: bytes) -> UploadedFile:
        result = self._send(
            "/file-service/v1/addFile", mac="EGOV-DIGDOC-WEB-API",
            files={"file": (filename, content)}, data={"title": filename, "description": "ANTOVA"},
        )
        return UploadedFile(_required(result, "hash"), _required(result, "fileType"))

    def ocr_text(self, file: UploadedFile, details: bool = False) -> dict[str, Any]:
        """Văn bản chỉ có chữ, không bảng."""
        return self._ocr(f"{OCR}/scan", file, details=details)

    def ocr_table(self, file: UploadedFile, details: bool = False) -> dict[str, Any]:
        """Văn bản có bảng."""
        return self._ocr(f"{OCR}/scan-table", file, details=details)

    def start_table_ocr(self, file: UploadedFile) -> str:
        """Cho file nhiều trang. Trả session_id để hỏi kết quả sau."""
        return _required(self._ocr(ASYNC_OCR, file, details=True, exporter="json"), "session_id")

    def table_ocr_result(self, session_id: str) -> dict[str, Any]:
        """Có "link" là đã xong. Chưa xong thì có num_of_remaining_pages."""
        return self._send(f"{ASYNC_OCR}/result", json={"session_id": session_id})

    def cancel_table_ocr(self, session_id: str) -> dict[str, Any]:
        return self._send(f"{ASYNC_OCR}/cancel", json={"session_id": session_id})

    def extract(self, kind: DocumentKind, file: UploadedFile, details: bool = False) -> dict[str, Any]:
        return self._ocr(kind.value, file, details=details)

    def extract_business_license_pages(self, page_hashes: list[str], details: bool = False) -> dict[str, Any]:
        """Đăng ký kinh doanh chụp thành nhiều ảnh, mỗi ảnh tải lên một lần."""
        body = {**TRACE, "page_hashes": page_hashes, "file_type": "images", "details": details}
        return self._send(DocumentKind.BUSINESS_LICENSE.value, json=body)

    def extract_template(self, file: UploadedFile, template_id: str) -> dict[str, Any]:
        """template_id tạo trên console-smartreader.vnpt.vn."""
        return self._ocr("/rpa-service/aidigdoc/template/ocr", file, template_id=template_id)

    def _ocr(self, path: str, file: UploadedFile, **extra: Any) -> dict[str, Any]:
        return self._send(path, json={**TRACE, "file_hash": file.hash, "file_type": file.file_type, **extra})

    def _send(self, path: str, mac: str = "mac-address", **options: Any) -> dict[str, Any]:
        body = self._http.json("POST", path, headers={**self._headers, "mac-address": mac}, **options)
        result = body.get("object")
        if body.get("message") != SUCCESS or not isinstance(result, dict):
            raise ExternalError("VNPT SmartReader không xử lý được file này.")
        return result


def _required(result: dict[str, Any], name: str) -> str:
    value = result.get(name)
    if not isinstance(value, str) or not value:
        raise ExternalError(UNREADABLE)
    return value
