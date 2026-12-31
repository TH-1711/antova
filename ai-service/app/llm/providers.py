"""Khác biệt giữa các nhà cung cấp: tham số riêng khi gọi LiteLLM và cách đọc lý do dừng."""

from typing import Any, NamedTuple, Protocol

import httpx

from app.config import Settings

CLAUDE_URL = "https://api.anthropic.com"
CLAUDE_HEADERS = {
    "anthropic-version": "2026-10-21",
    "anthropic-beta": "server-side-fallback-2026-07-01",
}


class Usage(NamedTuple):
    """Số token nhà cung cấp báo. None nghĩa là không báo."""

    input_tokens: int | None = None
    output_tokens: int | None = None


class Provider(Protocol):
    def options(self, name: str, schema: dict[str, Any]) -> dict[str, Any]:
        """Tham số thêm cho litellm.completion."""

    def read(self, result: Any, response: httpx.Response) -> tuple[str | None, str]:
        """Lý do dừng và chữ của câu trả lời."""

    def usage(self, response: httpx.Response) -> Usage:
        """Không ném lỗi, vì câu trả lời đã trả tiền không được mất chỉ do thiếu số liệu."""


class Claude:
    def __init__(self, http: httpx.Client) -> None:
        from litellm.llms.custom_httpx.http_handler import HTTPHandler

        # LiteLLM tự đổi anthropic-version về bản cũ và thêm header beta, nên đặt lại ngay trước khi gửi.
        http.event_hooks["request"].append(lambda request: request.headers.update(CLAUDE_HEADERS))
        self._client = HTTPHandler(client=http)

    def options(self, name: str, schema: dict[str, Any]) -> dict[str, Any]:
        return {
            "client": self._client,
            # Ghi rõ địa chỉ để biến ANTHROPIC_BASE_URL trên máy không đổi được nơi nhận dữ liệu.
            "api_base": CLAUDE_URL,
            "extra_headers": CLAUDE_HEADERS,
            "output_config": {"effort": "low", "format": {"type": "json_schema", "schema": schema}},
            # Bộ lọc an toàn từ chối nhầm thì máy chủ tự chuyển sang mô hình dự phòng.
            # Để trong extra_body, vì fallbacks ở ngoài là tính năng khác của LiteLLM.
            "extra_body": {"fallbacks": "default"},
        }

    def read(self, result: Any, response: httpx.Response) -> tuple[str | None, str]:
        """Đọc bản gốc: LiteLLM đổi schema_enforcement_failed thành stop và nối mọi đoạn chữ làm một."""
        message = response.json()
        texts = [block["text"] for block in message["content"] if block.get("type") == "text"]
        return message.get("stop_reason"), texts[-1] if texts else ""

    def usage(self, response: httpx.Response) -> Usage:
        return _read_usage(response, "input_tokens", "output_tokens")


class OpenAiCompatible:
    def __init__(self, settings: Settings, http: httpx.Client) -> None:
        import openai

        self._base_url = settings.base_url
        self._api_key = settings.api_key
        http.event_hooks["request"].append(self._set_headers)
        self._client = openai.OpenAI(
            api_key=settings.api_key, base_url=settings.base_url, http_client=http, max_retries=0,
        )

    def options(self, name: str, schema: dict[str, Any]) -> dict[str, Any]:
        return {
            "client": self._client,
            "api_base": self._base_url,
            "response_format": {
                "type": "json_schema",
                "json_schema": {"name": name, "strict": True, "schema": schema},
            },
        }

    def read(self, result: Any, response: httpx.Response) -> tuple[str | None, str]:
        choice = result.choices[0]
        return choice.finish_reason, choice.message.content or ""

    def usage(self, response: httpx.Response) -> Usage:
        return _read_usage(response, "prompt_tokens", "completion_tokens")

    def _set_headers(self, request: httpx.Request) -> None:
        """Đặt lại toàn bộ: SDK tự thêm OPENAI_ORG_ID, OPENAI_CUSTOM_HEADERS... có trên máy, kể cả đè khóa."""
        raw = request.headers.get("x-stainless-raw-response")
        request.headers = httpx.Headers({
            "host": request.url.netloc.decode("ascii"),
            "authorization": f"Bearer {self._api_key}",
            "accept": "application/json",
            "accept-encoding": "gzip, deflate",
            "content-type": "application/json",
            "content-length": str(len(request.content)),
            "user-agent": "antova-ai-service",
            # SDK đọc lại dấu này để biết trả về dạng nào cho LiteLLM.
            **({"x-stainless-raw-response": raw} if raw in ("true", "raw") else {}),
        })


def _read_usage(response: httpx.Response, input_name: str, output_name: str) -> Usage:
    """Đọc bản gốc: thiếu usage thì LiteLLM tự ước lượng, không phải số thật."""
    try:
        usage = response.json()["usage"]
        return Usage(_count(usage.get(input_name)), _count(usage.get(output_name)))
    except (AttributeError, LookupError, TypeError, ValueError):
        return Usage()


def _count(value: Any) -> int | None:
    """Chỉ nhận số nguyên vừa cột integer, để chữ lạ của nhà cung cấp không lọt vào nhật ký."""
    return value if type(value) is int and 0 <= value < 2**31 else None


def create_provider(settings: Settings, http: httpx.Client) -> Provider:
    return OpenAiCompatible(settings, http) if settings.provider == "openai" else Claude(http)
