"""Lỗi có tên riêng của cụm dữ liệu."""


class SourceError(Exception):
    """Nguồn ngoài trả lỗi hoặc trả nội dung không đọc được. Lời báo không chứa khóa."""


class MissingKeys(Exception):
    """Nguồn chưa được cấu hình. Lịch chạy bỏ qua nguồn này, không thay bằng dữ liệu giả."""
