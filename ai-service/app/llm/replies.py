"""Đọc trả lời của mô hình và đặt tên cho lỗi. Mã lỗi là chữ cố định, không lấy từ nhà cung cấp."""

import logging
from dataclasses import dataclass
from typing import TypeVar

import httpx
from pydantic import BaseModel, ValidationError

from app.errors import ModelError, ModelTimeout
from app.llm.providers import Usage
from app.llm.retry import TOO_SLOW, FailedCall

LOG = logging.getLogger(__name__)
T = TypeVar("T", bound=BaseModel)

HTTP_ERRORS = {
    401: "Khóa API không hợp lệ. Kiểm tra ANTOVA_LLM_API_KEY.",
    403: "Khóa API không có quyền dùng mô hình này.",
    404: "Không tìm thấy mô hình. Kiểm tra ANTOVA_LLM_MODEL.",
    413: "Hồ sơ quá dài so với giới hạn của mô hình.",
    429: "Dịch vụ AI đang quá tải hoặc hết hạn mức. Thử lại sau ít phút.",
    529: "Dịch vụ AI đang quá tải. Thử lại sau ít phút.",
}
UNREADABLE = "Dịch vụ AI trả về nội dung không đọc được."
REFUSED = "AI từ chối xử lý nội dung này."
CUT_OFF = "Câu trả lời của AI bị cắt giữa chừng. Vui lòng chạy lại."
# Claude dùng refusal, max_tokens, end_turn. Nhà cung cấp theo chuẩn OpenAI dùng content_filter, length, stop.
STOP_ERRORS = {
    "refusal": (REFUSED, "refused"),
    "content_filter": (REFUSED, "refused"),
    "max_tokens": (CUT_OFF, "cut_off"),
    "length": (CUT_OFF, "cut_off"),
}
WRONG_SHAPE = ("AI chưa trả được kết quả đúng mẫu. Vui lòng chạy lại.", "wrong_shape")
FINISHED = ("end_turn", "stop")


@dataclass(frozen=True)
class Reply:
    stop_reason: str | None
    text: str
    usage: Usage


def unreadable() -> FailedCall:
    return FailedCall(ModelError(UNREADABLE), "unreadable")


def http_failure(response: httpx.Response | None, timed_out: bool) -> FailedCall:
    """Dựa vào mã HTTP gốc, vì LiteLLM đổi 413 thành 400, 529 thành 500 và coi 408 là quá thời gian."""
    if response is not None and response.is_error:
        status = response.status_code
        request_id = response.headers.get("request-id") or response.headers.get("x-request-id")
        LOG.warning("Dịch vụ AI trả mã %s, request-id %s", status, request_id)
        message = HTTP_ERRORS.get(status, "Dịch vụ AI đang gặp lỗi. Vui lòng thử lại.")
        return FailedCall(ModelError(message), f"http_{status}")
    if timed_out:
        return FailedCall(ModelTimeout(TOO_SLOW), "timeout")
    if response is None:
        return FailedCall(ModelError("Không kết nối được dịch vụ AI."), "connection_error")
    return unreadable()


def parse(reply: Reply, output: type[T]) -> T:
    if reply.stop_reason not in FINISHED:
        LOG.warning("Mô hình dừng vì %s", reply.stop_reason)
        message, code = STOP_ERRORS.get(reply.stop_reason, WRONG_SHAPE)
        raise FailedCall(ModelError(message), code)
    try:
        return output.model_validate_json(reply.text)
    except ValidationError as e:
        # Không ghi nội dung lỗi: nó chứa chữ trong hồ sơ.
        LOG.warning("Kết quả của mô hình sai mẫu %s, %s lỗi", output.__name__, e.error_count())
        message, code = WRONG_SHAPE
        raise FailedCall(ModelError(message), code) from None
