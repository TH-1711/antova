"""Kiểm tra request gửi tới Claude và cách đọc trả lời, không ra mạng."""

import json
import subprocess

import httpx
import pytest

from app.config import Settings, load_settings
from app.errors import ModelError, ModelTimeout
from app.llm.claude_cli import ClaudeCliLlm
from app.llm.client import ClaudeLlm, LlmCall
from app.llm.json_reply import BadReply, parse
from app.llm.masking import mask
from app.requirements.schemas import ExtractionOutput
from app.risks.schemas import RiskOutput
from app.llm.schema import strict_schema
from app.shared import Page

DATA = Page(page=1, text="Gọi 0912 345 678")


def llm(handler) -> ClaudeLlm:
    return ClaudeLlm(Settings(mode="api", api_key="khoa-gia"), httpx.MockTransport(handler))


def reply(stop_reason: str, text: str = '{"requirements": []}') -> httpx.Response:
    return httpx.Response(200, json={"stop_reason": stop_reason, "content": [{"type": "text", "text": text}]})


def test_request_is_masked_and_structured() -> None:
    seen: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        return reply("end_turn")

    assert llm(handler).ask("Trích", DATA, ExtractionOutput).requirements == []
    body = json.loads(seen[0].content)
    assert seen[0].headers["x-api-key"] == "khoa-gia"
    assert "0912" not in body["messages"][0]["content"]
    assert body["output_config"]["format"]["type"] == "json_schema"


@pytest.mark.parametrize(("response", "message"), [
    (httpx.Response(401), "Khóa API"),
    (httpx.Response(429), "quá tải"),
    (httpx.Response(500), "gặp lỗi"),
    (httpx.Response(200, text="<html>"), "không đọc được"),
    (reply("refusal"), "từ chối"),
    (reply("max_tokens"), "bị cắt"),
    (reply("schema_enforcement_failed"), "đúng mẫu"),
    (reply("end_turn", "{}"), "đúng mẫu"),
])
def test_bad_replies_become_named_errors(response: httpx.Response, message: str) -> None:
    with pytest.raises(ModelError, match=message):
        llm(lambda _: response).ask("Trích", DATA, ExtractionOutput)


def test_timeout_has_its_own_error() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        raise httpx.ReadTimeout("chậm", request=request)

    with pytest.raises(ModelTimeout):
        llm(handler).ask("Trích", DATA, ExtractionOutput)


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


def test_settings_default_to_mock_and_reject_bad_values() -> None:
    assert load_settings({}).mode == "mock"
    assert "bi-mat" not in repr(load_settings({"ANTOVA_AI_MODE": "api", "ANTOVA_LLM_API_KEY": "bi-mat"}))
    for env in ({"ANTOVA_AI_MODE": "api"}, {"ANTOVA_AI_MODE": "that"}):
        with pytest.raises(RuntimeError):
            load_settings(env)


def test_masking_keeps_ids_but_hides_personal_numbers() -> None:
    uuid = "3f2504e0-4f89-11d3-9a0c-012345678901"
    assert mask(uuid) == uuid
    assert mask("CCCD 012345678901, a@b.vn, +84 912 345 678") == "CCCD [đã che], [đã che], [đã che]"


def test_each_call_is_measured_without_content() -> None:
    calls: list[LlmCall] = []
    body = {"stop_reason": "end_turn", "model": "claude-x", "usage": {"input_tokens": 120, "output_tokens": 8},
            "content": [{"type": "text", "text": '{"requirements": []}'}]}
    transport = httpx.MockTransport(lambda _: httpx.Response(200, json=body))
    ClaudeLlm(Settings(mode="api", api_key="khoa-gia"), transport, on_call=calls.append).ask(
        "Trích", DATA, ExtractionOutput)
    assert (calls[0].model, calls[0].input_tokens, calls[0].output_tokens) == ("claude-x", 120, 8)


@pytest.mark.parametrize("text", [
    '{"requirements": []}', '```json\n{"requirements": []}\n```', 'Kết quả:\n{"requirements": []}',
])
def test_json_is_found_in_plain_text(text: str) -> None:
    assert parse(text, ExtractionOutput).requirements == []


def test_bad_json_names_the_field_but_not_its_content() -> None:
    with pytest.raises(BadReply) as error:
        parse('{"requirements": [{"name": "Tên mật"}]}', ExtractionOutput)
    assert "requirements.0.quote" in str(error.value)
    assert "Tên mật" not in str(error.value)


def run_cli(monkeypatch: pytest.MonkeyPatch, *replies: dict) -> list[dict]:
    """Thay lệnh claude thật bằng các câu trả lời dặn trước."""
    seen, queue = [], list(replies)

    def fake_run(command: list[str], **options: object) -> subprocess.CompletedProcess:
        seen.append({"command": command, "input": options["input"]})
        return subprocess.CompletedProcess(command, 0, stdout=json.dumps(queue.pop(0)), stderr="")

    monkeypatch.setattr(subprocess, "run", fake_run)
    return seen


def test_cli_masks_data_and_asks_again_once(monkeypatch: pytest.MonkeyPatch) -> None:
    calls: list[LlmCall] = []
    usage = {"input_tokens": 2, "cache_read_input_tokens": 100, "output_tokens": 5}
    seen = run_cli(monkeypatch, {"result": "Xin lỗi", "usage": usage},
                   {"result": '{"requirements": []}', "usage": usage})
    assert ClaudeCliLlm("m", calls.append).ask("Trích", DATA, ExtractionOutput).requirements == []
    assert "0912" not in seen[0]["input"]
    assert "sai mẫu" in seen[1]["command"][-1]
    assert [call.input_tokens for call in calls] == [102, 102]


def test_cli_login_error_is_reported(monkeypatch: pytest.MonkeyPatch) -> None:
    run_cli(monkeypatch, {"is_error": True, "result": "Failed to authenticate"})
    with pytest.raises(ModelError, match="đăng nhập"):
        ClaudeCliLlm("m").ask("Trích", DATA, ExtractionOutput)
