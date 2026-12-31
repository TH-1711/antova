"""Gọi Claude qua lệnh claude trên máy, để chạy thử khi chưa có khóa API. Dịch vụ FastAPI không dùng đường này."""

import json
import logging
import subprocess
import tempfile
import time
from collections.abc import Callable
from typing import Any, TypeVar

from pydantic import BaseModel

from app.errors import ModelError, ModelTimeout
from app.llm.client import LlmCall
from app.llm.json_reply import ask_for_json

LOG = logging.getLogger(__name__)
T = TypeVar("T", bound=BaseModel)

TIMEOUT_SECONDS = 600
# Không nạp cấu hình, công cụ hay phiên của người dùng, để kết quả chỉ phụ thuộc vào prompt.
COMMAND = [
    "claude", "-p", "--safe-mode", "--tools", "", "--no-session-persistence",
    "--output-format", "json", "--effort", "low",
]


class ClaudeCliLlm:
    def __init__(self, model: str, on_call: Callable[[LlmCall], None] | None = None) -> None:
        self._model = model
        self._on_call = on_call

    def ask(self, instructions: str, data: BaseModel, output: type[T]) -> T:
        return ask_for_json(self._send, instructions, data, output)

    def _send(self, system: str, message: str) -> str:
        command = [*COMMAND, "--model", self._model, "--system-prompt", system]
        started = time.monotonic()
        try:
            # Chạy ở thư mục tạm để lệnh không đọc tài liệu của repo.
            with tempfile.TemporaryDirectory() as folder:
                done = subprocess.run(command, input=message, capture_output=True, text=True, encoding="utf-8",
                                      cwd=folder, timeout=TIMEOUT_SECONDS, check=False)
            reply = json.loads(done.stdout)
        except subprocess.TimeoutExpired:
            raise ModelTimeout("AI trả lời quá lâu. Vui lòng chạy lại.") from None
        except FileNotFoundError:
            raise ModelError("Máy chưa cài lệnh claude.") from None
        except ValueError:
            raise ModelError("Lệnh claude trả về nội dung không đọc được.") from None
        if reply.get("is_error"):
            LOG.warning("Lệnh claude báo lỗi: %s", str(reply.get("result"))[:200])
            raise ModelError("Lệnh claude báo lỗi. Nếu là lỗi đăng nhập thì chạy: claude auth login")
        if self._on_call:
            self._on_call(_measure(reply, self._model, time.monotonic() - started))
        return str(reply.get("result", ""))


def _measure(reply: dict[str, Any], model: str, seconds: float) -> LlmCall:
    usage = reply.get("usage") or {}
    read = sum(usage.get(key, 0) for key in ("input_tokens", "cache_creation_input_tokens", "cache_read_input_tokens"))
    return LlmCall(model, read, usage.get("output_tokens", 0), round(seconds, 1))
