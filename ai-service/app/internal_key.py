"""Chỉ backend được gọi dịch vụ này, kể cả khi nó có địa chỉ công khai."""

import hmac
import logging
from collections.abc import Awaitable, Callable

from fastapi import Request, Response
from fastapi.responses import JSONResponse

LOG = logging.getLogger(__name__)

# Khớp với KEY_HEADER trong AiClient của backend. Đổi thì đổi cả hai cùng test hợp đồng hai phía.
HEADER = "X-Antova-Ai-Key"
OPEN_PATH = "/health"


async def require_internal_key(request: Request, call_next: Callable[[Request], Awaitable[Response]]) -> Response:
    """Chặn trước khi đọc nội dung gửi lên. Đường dẫn mới tự được chặn, trừ khi ghi thêm ở đây."""
    if request.scope["path"] == OPEN_PATH or _accepts(request.app.state.internal_key, request.headers.get(HEADER, "")):
        return await call_next(request)
    LOG.warning("Từ chối lệnh thiếu hoặc sai khóa. Nếu là backend: đặt ANTOVA_AI_INTERNAL_KEY giống nhau ở hai dịch vụ.")
    return JSONResponse({"detail": "Dịch vụ AI từ chối yêu cầu. Liên hệ ANTOVA để được hỗ trợ."}, status_code=401)


def _accepts(expected: str, received: str) -> bool:
    """Chưa đặt khóa chỉ xảy ra ở mock, load_settings đã bảo đảm."""
    return not expected or hmac.compare_digest(expected.encode(), received.encode())
