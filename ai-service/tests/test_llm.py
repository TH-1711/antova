"""Kiểm tra request gửi tới nhà cung cấp và cách đọc trả lời, không ra mạng."""

import json
import logging
import socket
import threading
from collections.abc import Callable, Iterator

import httpx
import pytest

from app.config import Settings
from app.errors import ModelError, ModelTimeout
from app.llm.client import LiteLlm
from app.llm.masking import mask
from app.llm.schema import strict_schema
from app.requirements.schemas import ExtractionOutput
from app.risks.schemas import RiskOutput
from app.shared import Page
from fake_clock import FakeClock

DATA = Page(page=1, text="Gọi 0912 345 678")
EMPTY = '{"requirements": []}'
CLAUDE = Settings(mode="api", api_key="khoa-gia")
VNPT = Settings(mode="api", api_key="khoa-gia", model="openai/nha/v-pro", base_url="https://ai.example.vn/llm/v1")
BOTH = pytest.mark.parametrize("settings", [CLAUDE, VNPT], ids=["claude", "openai"])


@pytest.fixture(autouse=True)
def no_network(monkeypatch: pytest.MonkeyPatch) -> Iterator[None]:
    """Chặn mọi kết nối thật, kể cả những thứ LiteLLM tự tải ở luồng nền."""
    attempts: list[object] = []

    def refuse(*args: object, **_: object) -> None:
        attempts.append(args[0])
        raise OSError("Test không được ra mạng")

    monkeypatch.setattr(socket, "getaddrinfo", refuse)
    monkeypatch.setattr(socket, "create_connection", refuse)
    yield
    wait_for_background_logging()
    assert attempts == []


def wait_for_background_logging() -> None:
    """Chiếm hết luồng nền của LiteLLM cùng lúc, nghĩa là mọi việc xếp hàng trước đó đã xong."""
    from litellm.litellm_core_utils.thread_pool_executor import executor

    barrier = threading.Barrier(executor._max_workers + 1)
    for _ in range(executor._max_workers):
        executor.submit(barrier.wait, 10)
    barrier.wait(10)


def llm(
    handler: Callable[[httpx.Request], httpx.Response], settings: Settings = CLAUDE, clock: FakeClock | None = None,
) -> LiteLlm:
    return LiteLlm(settings, httpx.MockTransport(handler), clock or FakeClock())


def reply(stop_reason: str, *texts: str) -> httpx.Response:
    """Trả lời của Claude."""
    return httpx.Response(200, json={
        "id": "m1", "type": "message", "role": "assistant", "model": "claude-opus-5-6", "stop_reason": stop_reason,
        "content": [{"type": "text", "text": text} for text in texts or (EMPTY,)],
        "usage": {"input_tokens": 1, "output_tokens": 1},
    })


def choice(finish_reason: str, text: str | None = EMPTY) -> httpx.Response:
    """Trả lời theo chuẩn OpenAI. Không có usage, vì nhà cung cấp có thể bỏ trường này."""
    return httpx.Response(200, json={
        "id": "m1", "object": "chat.completion", "created": 1, "model": "v-pro",
        "choices": [{"index": 0, "finish_reason": finish_reason, "message": {"role": "assistant", "content": text}}],
    })


def test_claude_request_is_the_same_as_before_litellm() -> None:
    seen: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        return reply("end_turn")

    assert llm(handler).ask("Trích", DATA, ExtractionOutput).requirements == []
    assert [str(request.url) for request in seen] == ["https://api.anthropic.com/v1/messages"]
    headers, body = seen[0].headers, json.loads(seen[0].content)
    assert headers["x-api-key"] == "khoa-gia"
    assert headers["anthropic-version"] == "2026-10-21"
    assert headers["anthropic-beta"] == "server-side-fallback-2026-07-01"
    assert seen[0].extensions["timeout"] == {"connect": 5, "read": 45, "write": 45, "pool": 45}
    assert set(body) == {"model", "max_tokens", "system", "messages", "output_config", "fallbacks"}
    assert (body["model"], body["max_tokens"], body["fallbacks"]) == ("claude-opus-5-6", 16_000, "default")
    assert body["output_config"] == {
        "effort": "low", "format": {"type": "json_schema", "schema": strict_schema(ExtractionOutput)},
    }
    assert body["system"][0]["text"].endswith("\n\nTrích")
    assert "0912" not in seen[0].content.decode()
    assert "[đã che]" in body["messages"][0]["content"][0]["text"]


def test_openai_request_goes_only_to_configured_address(monkeypatch: pytest.MonkeyPatch) -> None:
    for name in ("OPENAI_BASE_URL", "OPENAI_API_BASE"):
        monkeypatch.setenv(name, "https://noi-khac.example.vn/v1")
    seen: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        return choice("stop")

    assert llm(handler, VNPT).ask("Trích", DATA, ExtractionOutput).requirements == []
    assert [str(request.url) for request in seen] == ["https://ai.example.vn/llm/v1/chat/completions"]
    body = json.loads(seen[0].content)
    assert seen[0].headers["authorization"] == "Bearer khoa-gia"
    assert body["model"] == "nha/v-pro"
    assert body["response_format"]["json_schema"]["strict"] is True
    assert body["response_format"]["json_schema"]["schema"] == strict_schema(ExtractionOutput)
    assert "0912" not in seen[0].content.decode()
    assert "[đã che]" in body["messages"][1]["content"]


def test_claude_address_ignores_machine_settings(monkeypatch: pytest.MonkeyPatch) -> None:
    for name in ("ANTHROPIC_BASE_URL", "ANTHROPIC_API_BASE"):
        monkeypatch.setenv(name, "https://noi-khac.example.vn")
    hosts: list[str] = []

    def handler(request: httpx.Request) -> httpx.Response:
        hosts.append(request.url.host)
        return reply("end_turn")

    llm(handler).ask("Trích", DATA, ExtractionOutput)
    assert hosts == ["api.anthropic.com"]


@BOTH
@pytest.mark.parametrize(("response", "message", "expected_calls"), [
    (httpx.Response(401), "Khóa API không hợp lệ", 1),
    (httpx.Response(403), "không có quyền", 1),
    (httpx.Response(404), "Không tìm thấy mô hình", 1),
    (httpx.Response(408), "gặp lỗi", 1),
    (httpx.Response(413), "quá dài", 1),
    (httpx.Response(429), "hết hạn mức", 3),
    (httpx.Response(500), "gặp lỗi", 3),
    (httpx.Response(529), "đang quá tải", 3),
    (httpx.Response(200, text="<html>"), "không đọc được", 1),
    (httpx.Response(307, headers={"location": "https://noi-khac.example.vn"}), "không đọc được", 1),
])
def test_http_errors_become_named_errors(
    settings: Settings, response: httpx.Response, message: str, expected_calls: int,
) -> None:
    calls: list[str] = []

    def handler(request: httpx.Request) -> httpx.Response:
        calls.append(request.url.host)
        return httpx.Response(response.status_code, headers=response.headers, content=response.content)

    with pytest.raises(ModelError, match=message):
        llm(handler, settings).ask("Trích", DATA, ExtractionOutput)
    assert len(calls) == expected_calls


@pytest.mark.parametrize(("settings", "response", "message"), [
    (CLAUDE, reply("refusal"), "từ chối"),
    (CLAUDE, reply("max_tokens"), "bị cắt"),
    (CLAUDE, reply("schema_enforcement_failed"), "đúng mẫu"),
    (CLAUDE, reply("end_turn", "{}"), "đúng mẫu"),
    (VNPT, choice("content_filter"), "từ chối"),
    (VNPT, choice("length"), "bị cắt"),
    (VNPT, choice("stop", "{}"), "đúng mẫu"),
    (VNPT, choice("stop", "Đây là kết quả"), "đúng mẫu"),
    (VNPT, choice("stop", None), "đúng mẫu"),
])
def test_unusable_replies_become_named_errors(settings: Settings, response: httpx.Response, message: str) -> None:
    with pytest.raises(ModelError, match=message):
        llm(lambda _: response, settings).ask("Trích", DATA, ExtractionOutput)


def broken(body: object) -> httpx.Response:
    return httpx.Response(200, json=body)


@pytest.mark.parametrize(("settings", "body"), [
    *[(VNPT, {"id": "m1", "object": "chat.completion", "created": 1, "model": "v-pro"} | part) for part in (
        {}, {"choices": []}, {"choices": None}, {"choices": {}}, {"choices": [None]},
        {"choices": [{"index": 0, "finish_reason": "stop"}]},
        {"choices": [{"index": 0, "finish_reason": "stop", "message": None}]},
        {"choices": [{"index": 0, "finish_reason": "stop", "message": {"role": "assistant", "content": 5}}]},
    )],
    *[(CLAUDE, {"id": "m1", "type": "message", "role": "assistant", "model": "x", "stop_reason": "end_turn",
                "usage": {"input_tokens": 1, "output_tokens": 1}} | part) for part in (
        {}, {"content": None}, {"content": "chữ"}, {"content": [None]}, {"content": [{"type": "text"}]},
        {"content": [{"type": "text", "text": None}]},
    )],
    (CLAUDE, []), (VNPT, []), (CLAUDE, None), (VNPT, None), (CLAUDE, "chữ"), (VNPT, "chữ"),
])
def test_broken_success_replies_are_unreadable(settings: Settings, body: object) -> None:
    with pytest.raises(ModelError, match="không đọc được"):
        llm(lambda _: broken(body), settings).ask("Trích", DATA, ExtractionOutput)


def test_thinking_without_token_details_keeps_the_paid_answer() -> None:
    """LiteLLM tự đếm token của phần suy nghĩ khi usage thiếu, và bộ đếm mặc định phải tải từ mạng."""
    body = json.loads(reply("end_turn").content)
    body["content"].insert(0, {"type": "thinking", "thinking": "Đang đọc hồ sơ", "signature": "s"})
    assert llm(lambda _: broken(body)).ask("Trích", DATA, ExtractionOutput).requirements == []


def test_machine_openai_settings_are_not_sent(monkeypatch: pytest.MonkeyPatch) -> None:
    for name in ("OPENAI_ORG_ID", "OPENAI_ORGANIZATION", "OPENAI_PROJECT_ID"):
        monkeypatch.setenv(name, "rieng-cua-may")
    monkeypatch.setenv("OPENAI_CUSTOM_HEADERS", "X-May: rieng-cua-may\nAuthorization: Bearer rieng-cua-may")
    seen: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        return choice("stop")

    llm(handler, VNPT).ask("Trích", DATA, ExtractionOutput)
    assert "rieng-cua-may" not in str(seen[0].headers.raw)
    assert seen[0].headers["authorization"] == "Bearer khoa-gia"

def test_answer_is_the_last_text_when_fallback_model_takes_over() -> None:
    assert llm(lambda _: reply("end_turn", "nửa chừng", EMPTY)).ask("Trích", DATA, ExtractionOutput).requirements == []


@BOTH
@pytest.mark.parametrize(("failure", "error", "expected_calls"), [
    (httpx.ReadTimeout, ModelTimeout, 1), (httpx.ConnectTimeout, ModelTimeout, 3), (httpx.ConnectError, ModelError, 3),
])
def test_only_failures_before_sending_are_retried(
    settings: Settings, failure: type[httpx.TransportError], error: type[Exception], expected_calls: int,
) -> None:
    calls: list[str] = []

    def handler(request: httpx.Request) -> httpx.Response:
        calls.append(request.url.host)
        raise failure("hỏng", request=request)

    with pytest.raises(error):
        llm(handler, settings).ask("Trích", DATA, ExtractionOutput)
    assert len(calls) == expected_calls


@BOTH
@pytest.mark.parametrize("status", [200, 500])
def test_logs_hide_key_prompt_and_answer(
    settings: Settings, status: int, monkeypatch: pytest.MonkeyPatch,
    caplog: pytest.LogCaptureFixture, capfd: pytest.CaptureFixture[str],
) -> None:
    model = llm(lambda _: httpx.Response(status, json={"error": {"type": "x", "message": "BI-MAT-TRA-LOI"}}), settings)
    if status == 200:
        answer = '{"requirements": [], "ghi_chu": "BI-MAT-TRA-LOI"}'
        good = reply("end_turn", answer) if settings is CLAUDE else choice("stop", answer)
        model = llm(lambda _: good, settings)
    # Logger gốc mở hết cỡ, như khi ai đó bật DEBUG để dò lỗi.
    caplog.set_level(logging.DEBUG)
    try:
        model.ask("BI-MAT-HUONG-DAN", Page(page=1, text="BI-MAT-HO-SO"), ExtractionOutput)
    except ModelError:
        assert status == 500
    wait_for_background_logging()

    captured = capfd.readouterr()
    logs = caplog.text + captured.out + captured.err
    assert "BI-MAT" not in logs
    assert "khoa-gia" not in logs


def test_litellm_sends_no_usage_data() -> None:
    import litellm

    llm(lambda _: reply("end_turn"))
    assert getattr(litellm, "telemetry", False) is False
    assert [*litellm.callbacks, *litellm.input_callback, *litellm.success_callback, *litellm.failure_callback] == []

def test_schema_keeps_fields_but_drops_unsupported_limits() -> None:
    schema = strict_schema(RiskOutput)
    warning = schema["$defs"]["Warning"]
    assert set(warning["required"]) == {"title", "detail", "severity", "lossCaseId", "page", "quote"}
    assert warning["additionalProperties"] is False
    assert "maxLength" not in json.dumps(schema)
    assert "exclusiveMinimum" not in json.dumps(schema)


def test_mask_leaves_money_and_tender_code() -> None:
    kept = "Gói IB2500123456 giá 1.000.000.000.000 VND, tối thiểu 900.000.000 VND"
    assert mask(kept) == kept
    assert mask("a.b@c.vn, +84 912345678, 001234567890") == "[đã che], [đã che], [đã che]"


def test_masking_keeps_ids_but_hides_personal_numbers() -> None:
    uuid = "3f2504e0-4f89-11d3-9a0c-012345678901"
    assert mask(uuid) == uuid
    assert mask("CCCD 012345678901, a@b.vn, +84 912 345 678") == "CCCD [đã che], [đã che], [đã che]"
