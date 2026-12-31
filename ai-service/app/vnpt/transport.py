"""Gọi HTTP tới VNPT: một hạn chờ chung, đổi mọi lỗi thành lỗi có tên. Không tự gọi lại."""

import json
import logging
from typing import Any

import httpx

from app.errors import ExternalError, ExternalTimeout
from app.llm.retry import CONNECT_SECONDS, Clock, LimitedStream

LOG = logging.getLogger(__name__)

# Backend chờ tối đa 60 giây.
TIMEOUT_SECONDS = 45
TOO_SLOW = "Dịch vụ VNPT trả lời quá lâu. Vui lòng thử lại."
UNREADABLE = "Dịch vụ VNPT trả về nội dung không đọc được."
HTTP_ERRORS = {
    401: "Khóa VNPT không hợp lệ hoặc đã hết hạn.",
    403: "Khóa VNPT không có quyền dùng chức năng này.",
    429: "Dịch vụ VNPT đang quá tải hoặc hết hạn mức. Thử lại sau ít phút.",
}


class VnptHttp:
    def __init__(
        self, base_url: str, transport: httpx.BaseTransport | None = None, clock: Clock = Clock(),
    ) -> None:
        timeout = httpx.Timeout(TIMEOUT_SECONDS, connect=CONNECT_SECONDS)
        self._client = httpx.Client(base_url=base_url, timeout=timeout, transport=transport)
        self._clock = clock

    def close(self) -> None:
        self._client.close()

    def text(self, method: str, path: str, **options: Any) -> str:
        deadline = self._clock.now() + TIMEOUT_SECONDS
        try:
            with self._client.stream(method, path, **options) as response:
                if not response.is_success:
                    # Không ghi nội dung trả lời: có thể chứa chữ trong hồ sơ.
                    LOG.warning("VNPT %s trả mã %s", path, response.status_code)
                    message = HTTP_ERRORS.get(response.status_code, "Dịch vụ VNPT đang gặp lỗi. Vui lòng thử lại.")
                    raise ExternalError(message, response.status_code)
                response.stream = LimitedStream(response.stream, self._clock, deadline)
                response.read()
                return response.text
        except httpx.TimeoutException:
            raise ExternalTimeout(TOO_SLOW) from None
        except httpx.HTTPError as e:
            LOG.warning("Lỗi kết nối VNPT %s: %s", path, type(e).__name__)
            raise ExternalError("Không kết nối được dịch vụ VNPT.") from None

    def json(self, method: str, path: str, **options: Any) -> dict[str, Any]:
        return parse_json(self.text(method, path, **options))


def parse_json(text: str) -> dict[str, Any]:
    try:
        body = json.loads(text)
    except ValueError:
        raise ExternalError(UNREADABLE) from None
    if not isinstance(body, dict):
        raise ExternalError(UNREADABLE)
    return body


def idg_headers(access_token: str, token_id: str, token_key: str) -> dict[str, str]:
    """Bộ header chung của cổng IDG, dùng cho SmartReader và SmartBot."""
    return {
        "Authorization": f"Bearer {access_token.removeprefix('Bearer ')}",
        "Token-id": token_id,
        "Token-key": token_key,
    }
