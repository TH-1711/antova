"""Nhật ký các lần gọi mô hình: chỉ số liệu vận hành, không có nội dung hồ sơ.

Ghi ở luồng nền, nên database hỏng hay chậm không làm chậm hoặc làm hỏng kết quả AI.
"""

import logging
import queue
import threading
from dataclasses import dataclass, field
from datetime import UTC, datetime
from typing import Protocol
from uuid import UUID, uuid4

LOG = logging.getLogger(__name__)

# Đầy hàng chờ nghĩa là database đã kẹt từ lâu, khi đó bỏ dòng mới.
MAX_WAITING = 1000
SLOW_SECONDS = 10
CLOSE_SECONDS = 3


@dataclass(frozen=True)
class CallRecord:
    """Đúng các cột của bảng ai.llm_log. Không thêm trường chứa chữ lấy từ prompt hay từ nhà cung cấp."""

    request_id: UUID
    attempt: int
    feature: str
    model: str
    duration_ms: int
    status: str = "DONE"
    error_code: str | None = None
    input_tokens: int | None = None
    output_tokens: int | None = None
    id: UUID = field(default_factory=uuid4)
    created_at: datetime = field(default_factory=lambda: datetime.now(UTC))


class Sink(Protocol):
    def write(self, record: CallRecord) -> None: ...

    def close(self) -> None: ...


class CallLog:
    def __init__(self, sink: Sink) -> None:
        self._sink = sink
        self._waiting: queue.Queue[CallRecord | None] = queue.Queue(MAX_WAITING)
        self._lock = threading.Lock()
        self._warned = False
        self._worker = threading.Thread(target=self._work, name="antova-llm-log", daemon=True)
        self._worker.start()

    def add(self, record: CallRecord) -> None:
        """Trả về ngay, không ném lỗi."""
        self._put(record)

    def close(self) -> None:
        """Chờ ghi nốt trong vài giây. Database đang kẹt thì bỏ phần còn lại để dịch vụ tắt được."""
        self._put(None)
        self._worker.join(CLOSE_SECONDS)
        if self._worker.is_alive():
            self._warn("còn dòng chưa ghi khi tắt")

    def _put(self, item: CallRecord | None) -> None:
        try:
            self._waiting.put_nowait(item)
        except queue.Full:
            self._warn("hàng chờ đầy")

    def _work(self) -> None:
        while (record := self._waiting.get()) is not None:
            alarm = threading.Timer(SLOW_SECONDS, self._warn, ["database phản hồi chậm"])
            alarm.daemon = True
            alarm.start()
            try:
                self._sink.write(record)
            except Exception as e:  # noqa: BLE001 - nhật ký hỏng thì kết quả AI vẫn phải trả về
                # Chỉ ghi tên lỗi: câu báo lỗi có thể chứa địa chỉ và tài khoản database.
                self._warn(type(e).__name__)
            finally:
                alarm.cancel()
        self._sink.close()

    def _warn(self, reason: str) -> None:
        """Cảnh báo một lần cho tới khi khởi động lại, vì database tắt thì lần gọi nào cũng lỗi."""
        with self._lock:
            if self._warned:
                return
            self._warned = True
        LOG.warning("Không ghi được nhật ký gọi AI vào ai.llm_log: %s. Các lỗi sau không báo lại.", reason)


def create_call_log(url: str) -> CallLog | None:
    """None nghĩa là không ghi nhật ký. Dịch vụ vẫn chạy bình thường."""
    if not url:
        LOG.warning("ANTOVA_AI_DB_URL để trống nên không ghi nhật ký gọi AI.")
        return None
    from app.llm.postgres import PostgresSink

    try:
        return CallLog(PostgresSink(url))
    except ImportError:
        LOG.warning("Chưa cài gói psycopg nên không ghi nhật ký gọi AI. Chạy: npm run setup")
        return None
