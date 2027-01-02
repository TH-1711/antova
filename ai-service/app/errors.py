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


class PriceInText(AiError):
    """Người dùng gõ giá dự thầu vào nội dung sắp gửi cho mô hình. Không gửi gì cả."""

    status = 422


class MissingDocument(AiError):
    """Chế độ api cần HSMT mà backend chưa gửi trang nào."""

    status = 422


class DocumentTooLong(AiError):
    status = 422


class StoreUnavailable(AiError):
    """The index could not be stored. The tender itself is safe with the backend, and can be indexed again."""

    status = 503


class SourceUnavailable(AiError):
    """A public source outside, such as the press, could not be read."""
