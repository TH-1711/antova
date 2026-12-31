"""Ghi nhật ký gọi mô hình vào bảng ai.llm_log. Bảng do Liquibase bên backend tạo."""

import logging
from dataclasses import asdict
from typing import Any

from app.llm.call_log import CallRecord

CONNECT_SECONDS = 3
STATEMENT_MS = 3000

INSERT = """
insert into ai.llm_log (
    id, created_at, request_id, attempt, feature, model, status, error_code, input_tokens, output_tokens, duration_ms
) values (
    %(id)s, %(created_at)s, %(request_id)s, %(attempt)s, %(feature)s, %(model)s, %(status)s, %(error_code)s,
    %(input_tokens)s, %(output_tokens)s, %(duration_ms)s
)
"""


class PostgresSink:
    """Giữ một kết nối, mở ở lần ghi đầu tiên. Chỉ luồng nền của CallLog dùng, nên không cần khóa."""

    def __init__(self, url: str) -> None:
        import psycopg  # Chỉ cần khi có ANTOVA_AI_DB_URL ở chế độ api.

        # Log của gói có thể chứa địa chỉ database. CallLog tự cảnh báo thay cho nó.
        logging.getLogger("psycopg").setLevel(logging.CRITICAL)
        self._psycopg = psycopg
        self._url = url
        self._connection: Any = None

    def write(self, record: CallRecord) -> None:
        reused = self._connection is not None
        try:
            self._insert(record)
        except self._psycopg.Error:
            # Kết nối cũ đứt do database khởi động lại thì nối lại một lần, không mất dòng này.
            dropped = reused and self._connection.closed
            self.close()
            if not dropped:
                raise
            self._insert(record)

    def close(self) -> None:
        if self._connection is not None:
            self._connection.close()
            self._connection = None

    def _insert(self, record: CallRecord) -> None:
        if self._connection is None:
            self._connection = self._psycopg.connect(
                self._url, autocommit=True, connect_timeout=CONNECT_SECONDS,
                application_name="antova-ai", options=f"-c statement_timeout={STATEMENT_MS}",
            )
        self._connection.execute(INSERT, asdict(record))
