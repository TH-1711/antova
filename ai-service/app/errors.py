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


class RealAiNotAllowed(AiError):
    """Chế độ api nhưng backend không cho công ty này dùng AI thật."""

    status = 403


class MissingDocument(AiError):
    """Chế độ api cần HSMT mà backend chưa gửi trang nào."""

    status = 422
