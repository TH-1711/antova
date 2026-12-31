"""Lớp chặn thứ hai trước khi tốn tiền: backend đã chặn, nhưng có thể chưa kịp biết chế độ vừa đổi."""

from app.errors import RealAiNotAllowed
from app.shared import AiRequest


def require_real_ai(request: AiRequest) -> None:
    """Gọi ngay sau nhánh mock, trước mọi việc của chế độ api."""
    if not request.real_ai_allowed:
        raise RealAiNotAllowed("Tính năng AI chưa được bật cho công ty của bạn. Liên hệ ANTOVA để được bật.")
