"""Lỗi có tên riêng. Lời báo do ta viết và được đưa tới người dùng, nên không chứa chi tiết kỹ thuật."""


class AiError(Exception):
    status = 502

    def __init__(self, message: str) -> None:
        super().__init__(message)
        self.message = message


class ModelError(AiError):
    """Mô hình trả lỗi hoặc trả kết quả không dùng được."""


class ModelTimeout(AiError):
    status = 504


class ExternalError(AiError):
    """Dịch vụ VNPT trả lỗi hoặc trả nội dung không dùng được."""

    def __init__(self, message: str, upstream_status: int | None = None) -> None:
        super().__init__(message)
        self.upstream_status = upstream_status


class ExternalTimeout(AiError):
    status = 504


class MissingDocument(AiError):
    """Chế độ api cần HSMT mà backend chưa gửi trang nào."""

    status = 422


class DocumentTooLong(AiError):
    """Nội dung vượt mức mô hình đọc được trong một lần. Không tự cắt, vì có thể mất yêu cầu gây loại."""

    status = 422
