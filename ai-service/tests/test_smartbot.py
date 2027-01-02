"""TovaBot and the agent team on VNPT SmartBot: the request, the streamed reply, the retries and the settings. No network."""

import json
import time
from collections.abc import Callable
from contextlib import contextmanager
from types import SimpleNamespace

import httpx
import pytest
from fastapi.testclient import TestClient

from app.answers.schemas import AnswerOutput
from app.config import SmartBotKeys, load_settings
from app.errors import ModelError, ModelTimeout
from app.llm import fallback, smartbot
from app.llm.client import LlmCall
from app.llm.fallback import answering_model, claude_models, rewriting_model, team_model
from app.llm.smartbot import MAX_PROMPT_CHARS, TASK, SmartBotLlm
from app import main
from app.main import app
from app.requirements.schemas import ExtractionRequest
from app.shared import Page

KEYS = SmartBotKeys("secret-token", "secret-id", "secret-key", "bot-1")
NAMES = ("ACCESS_TOKEN", "TOKEN_ID", "TOKEN_KEY", "BOT_ID")
ENV = {"ANTOVA_LLM_TOVABOT": "smartbot"} | {f"ANTOVA_VNPT_SMARTBOT_{name}": f"secret-{name}" for name in NAMES}
DATA = ExtractionRequest(tender_code="IB2500123456", pages=[Page(page=1, text="Gọi 0912 345 678")])
ANSWER = '{"found": false, "answer": "Chưa tìm thấy", "citations": []}'
LOSS = {"id": "l1", "title": "Trượt thầu", "category": "Phần mềm", "reason": "Thiếu hợp đồng", "lesson": "Kiểm tra sớm"}
USAGE = {"summary": {"prompt_tokens": 120, "completion_tokens": 8}}


def message(text: str, status: int) -> str:
    sb = {"card_data": [{"type": "text", "text": text}], "card_data_info": {"status": status}, "genai_usage": USAGE}
    return "data:" + json.dumps({"message": "IDG-00000000", "object": {"sb": sb}})


def stream(text: str) -> httpx.Response:
    """The way the bot streams: every message repeats the whole text so far."""
    return httpx.Response(200, text="\n\n".join([message(text[:5], 1), message(text, 2), ""]))


def bot(handler: Callable, on_call: Callable = lambda _: None, seconds: float = 50) -> SmartBotLlm:
    return SmartBotLlm(KEYS, seconds, httpx.MockTransport(handler), on_call)


@pytest.fixture(autouse=True)
def pauses(monkeypatch: pytest.MonkeyPatch) -> list[float]:
    """The pauses that were asked for. No test really waits."""
    asked: list[float] = []
    monkeypatch.setattr(smartbot, "time", SimpleNamespace(monotonic=time.monotonic, sleep=asked.append))
    return asked


def queue(*texts: str) -> tuple[Callable, list[httpx.Request]]:
    left, seen = list(texts), []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        return stream(left.pop(0))

    return handler, seen


def test_request_carries_both_prompts_and_no_private_number() -> None:
    handler, seen = queue(ANSWER, ANSWER)
    model = bot(handler)
    for _ in range(2):
        assert model.ask("Trả lời", DATA, AnswerOutput).answer == "Chưa tìm thấy"
    first, second = (json.loads(request.content) for request in seen)
    assert seen[0].headers["authorization"] == "Bearer secret-token"
    assert (seen[0].headers["token-id"], seen[0].headers["token-key"]) == ("secret-id", "secret-key")
    assert first["bot_id"] == "bot-1"
    assert "Trả lời" in first["settings"]["system_prompt"]
    # The bot drops an advance_prompt that has no {query} in it.
    assert first["settings"]["advance_prompt"].endswith("{query}")
    assert first["text"] == TASK
    # Without the shape of the reply the real bot writes "found: true" line by line instead of JSON.
    assert '{"found": ..., "answer": "...", "citations": [...]}' in first["settings"]["advance_prompt"]
    assert "0912" not in seen[0].content.decode()
    assert first["session_id"] != second["session_id"]


def test_call_is_measured() -> None:
    calls: list[LlmCall] = []
    bot(queue(ANSWER)[0], calls.append).ask("Trả lời", DATA, AnswerOutput)
    assert (calls[0].model, calls[0].input_tokens, calls[0].output_tokens) == ("smartbot", 120, 8)


def test_wrong_format_is_asked_again_once() -> None:
    handler, seen = queue("Xin chào, tôi là Trợ lý GenAI", ANSWER)
    assert bot(handler).ask("Trả lời", DATA, AnswerOutput).found is False
    assert len(seen) == 2
    handler, seen = queue("Xin chào", "D", ANSWER)
    with pytest.raises(ModelError, match="đúng mẫu"):
        bot(handler).ask("Trả lời", DATA, AnswerOutput)
    assert len(seen) == 2


@pytest.mark.parametrize(("response", "shown"), [
    (httpx.Response(401, text="hồ sơ mật"), "Khóa VNPT"),
    (httpx.Response(429, text="hồ sơ mật"), "quá tải"),
    (httpx.Response(500, text="hồ sơ mật"), "gặp lỗi"),
    (httpx.Response(200, text="<html>hồ sơ mật"), "không trả về"),
    (httpx.Response(200, text='data:{"message": "hồ sơ mật", "object": null}'), "không trả về"),
    (httpx.Response(200, text=message("hồ sơ mật", 1)), "không trả về"),
])
def test_bad_replies_become_named_errors(response: httpx.Response, shown: str,
                                         caplog: pytest.LogCaptureFixture) -> None:
    with pytest.raises(ModelError, match=shown) as error:
        bot(lambda _: response).ask("Trả lời", DATA, AnswerOutput)
    assert "mật" not in caplog.text + error.value.message


@pytest.mark.parametrize(("problem", "kind"), [(httpx.ReadTimeout, ModelTimeout), (httpx.ConnectError, ModelError)])
def test_network_errors_have_their_own_kind(problem: type[Exception], kind: type[Exception]) -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        raise problem("x", request=request)

    with pytest.raises(kind):
        bot(handler).ask("Trả lời", DATA, AnswerOutput)


def test_prompt_over_the_limit_is_never_sent() -> None:
    handler, seen = queue(ANSWER)
    with pytest.raises(ModelError, match="quá dài"):
        long = ExtractionRequest(tender_code="IB2500123456", pages=[Page(page=1, text="a" * MAX_PROMPT_CHARS)])
        bot(handler).ask("Trả lời", long, AnswerOutput)
    assert seen == []


def failing(*first: httpx.Response | Exception) -> tuple[Callable, list[httpx.Request]]:
    """Fails with each of these in turn, then answers."""
    left, seen = list(first), []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        problem = left.pop(0) if left else stream(ANSWER)
        if isinstance(problem, Exception):
            raise problem
        return problem

    return handler, seen


@pytest.mark.parametrize("problem", [
    httpx.Response(429), httpx.Response(500), httpx.Response(503), httpx.Response(200, text=message("dở", 1)),
    httpx.ReadTimeout("x"), httpx.ConnectError("x"),
])
def test_passing_problem_is_tried_again_with_longer_pauses(problem: object, pauses: list[float]) -> None:
    handler, seen = failing(problem, problem)
    assert bot(handler).ask("Trả lời", DATA, AnswerOutput).answer == "Chưa tìm thấy"
    assert len({json.loads(request.content)["session_id"] for request in seen}) == 3
    assert 0.8 <= pauses[0] <= 1.2 < 1.6 <= pauses[1] <= 2.4


def test_gives_up_after_three_calls() -> None:
    handler, seen = failing(*[httpx.Response(500)] * 5)
    with pytest.raises(ModelError, match="gặp lỗi"):
        bot(handler).ask("Trả lời", DATA, AnswerOutput)
    assert len(seen) == 3


@pytest.mark.parametrize("status", [400, 401, 403, 404])
def test_lasting_problem_is_not_tried_again(status: int, pauses: list[float]) -> None:
    handler, seen = failing(httpx.Response(status))
    with pytest.raises(ModelError):
        bot(handler).ask("Trả lời", DATA, AnswerOutput)
    assert (len(seen), pauses) == (1, [])


def test_no_new_call_when_time_is_nearly_over() -> None:
    handler, seen = failing(httpx.Response(500))
    with pytest.raises(ModelError):
        bot(handler, seconds=smartbot.MIN_CALL_SECONDS).ask("Trả lời", DATA, AnswerOutput)
    assert len(seen) == 1


def test_one_call_never_waits_longer_than_the_time_left() -> None:
    for seconds, expected in ((50, smartbot.CALL_SECONDS), (8, 8)):
        handler, seen = queue(ANSWER)
        bot(handler, seconds=seconds).ask("Trả lời", DATA, AnswerOutput)
        assert seen[0].extensions["timeout"]["read"] == pytest.approx(expected, abs=0.5)


def test_settings_choose_who_answers() -> None:
    api = {"ANTOVA_AI_MODE": "api", "ANTOVA_LLM_API_KEY": "key"}
    # Keys alone change nothing: SmartBot has to be chosen.
    unchosen = load_settings(ENV | api | {"ANTOVA_LLM_TOVABOT": ""})
    assert answering_model(unchosen) is None
    assert [one.name for one in rewriting_model(unchosen).models] == ["claude-haiku-5-5"]
    for env in (ENV, ENV | api):
        settings = load_settings(env)
        # A Claude key does not make Claude a backup.
        assert [one.name for one in answering_model(settings).models] == ["smartbot"]
        assert [one.name for one in rewriting_model(settings).models] == ["smartbot"]
    assert rewriting_model(load_settings({})) is None


CLAUDE = {"ANTOVA_AI_MODE": "api", "ANTOVA_LLM_API_KEY": "key", "ANTOVA_LLM_FALLBACK_MODELS": "claude-haiku-5-5"}
JUST_KEYS = {name: value for name, value in ENV.items() if name != "ANTOVA_LLM_TOVABOT"}


def team_of(env: dict[str, str]) -> list[str] | None:
    settings = load_settings(env)
    model = team_model(settings, claude_models(settings) if settings.mode == "api" else None)
    return [one.name for one in model.models] if model else None


@pytest.mark.parametrize(("env", "models"), [
    # The keys are enough, and nothing puts Claude behind SmartBot.
    (JUST_KEYS, ["smartbot"]),
    (JUST_KEYS | CLAUDE, ["smartbot"]),
    (JUST_KEYS | CLAUDE | {"ANTOVA_LLM_AGENTS": "smartbot"}, ["smartbot"]),
    (JUST_KEYS | CLAUDE | {"ANTOVA_LLM_AGENTS": "claude"}, ["claude-sonnet-5-6", "claude-haiku-5-5"]),
    # A machine without keys still runs on samples.
    ({}, None),
    (JUST_KEYS | {"ANTOVA_LLM_AGENTS": "claude"}, None),
])
def test_the_agent_team_runs_on_smartbot_unless_told_otherwise(env: dict, models: list[str] | None) -> None:
    assert team_of(env) == models
    assert answering_model(load_settings(env)) is None


def test_the_agent_team_never_falls_to_claude_unnoticed() -> None:
    with pytest.raises(RuntimeError, match="ANTOVA_LLM_AGENTS=claude"):
        team_of(CLAUDE)


def test_bad_settings_stop_the_start_without_showing_keys() -> None:
    assert "secret-T" not in repr(load_settings(ENV))
    assert load_settings(ENV | {"ANTOVA_VNPT_SMARTBOT_ACCESS_TOKEN": "Bearer abc"}).smartbot.access_token == "abc"
    for env, named in ((ENV | {"ANTOVA_VNPT_SMARTBOT_BOT_ID": " "}, "SMARTBOT_BOT_ID"),
                       (ENV | {"ANTOVA_VNPT_SMARTBOT_ACCESS_TOKEN": "Bearer "}, "ACCESS_TOKEN"),
                       ({"ANTOVA_LLM_TOVABOT": "gpt"}, "ANTOVA_LLM_TOVABOT"),
                       ({"ANTOVA_LLM_AGENTS": "gpt"}, "ANTOVA_LLM_AGENTS"),
                       ({"ANTOVA_LLM_AGENTS": "smartbot"}, "SMARTBOT_ACCESS_TOKEN"),
                       ({"ANTOVA_VNPT_SMARTBOT_BOT_ID": "x"}, "SMARTBOT_TOKEN_KEY")):
        with pytest.raises(RuntimeError, match=named) as error:
            load_settings(env)
        assert "secret" not in str(error.value)


def test_rewrite_and_answer_fit_in_the_time_of_the_backend() -> None:
    assert fallback.SMARTBOT_REWRITE_SECONDS + fallback.SMARTBOT_ANSWER_SECONDS < 60


def test_only_tovabot_leaves_mock_mode(monkeypatch: pytest.MonkeyPatch, context: dict) -> None:
    """Sample requirements of the mock mode must not reach a real answer, and the other features stay on samples."""
    handler, seen = queue(ANSWER)
    monkeypatch.setattr(fallback, "SmartBotLlm", lambda *_: bot(handler))
    for name, value in (ENV | {"ANTOVA_AI_MODE": "mock"}).items():
        monkeypatch.setenv(name, value)
    context["requirements"].append(context["requirements"][0] | {"name": "[Mẫu] Hiệu lực bảo lãnh"})
    with TestClient(app) as client:
        answer = client.post("/v1/answers", json={"question": "Bảo hành?", "context": context, "pages": []})
        risks = client.post("/v1/risk-scans", json={"context": context, "lossCases": [LOSS]})
    assert answer.json()["mode"] == "API"
    prompt = json.loads(seen[0].content)["settings"]["advance_prompt"]
    assert "Hợp đồng tương tự" in prompt
    assert "[Mẫu]" not in prompt
    assert (risks.status_code, risks.json().get("mode")) == (200, "MOCK")


def test_only_the_agent_team_leaves_mock_mode(monkeypatch: pytest.MonkeyPatch, context: dict) -> None:
    """Writers, reviewer and orchestrator share one model. Every other feature stays on samples."""
    handed: list = []

    @contextmanager
    def record(model, url, moderator, remote, colleagues, orchestrator):  # noqa: ANN001, ANN202
        handed.extend([model, orchestrator])
        yield None

    monkeypatch.setattr(main, "open_run_service", record)
    for name, value in (JUST_KEYS | {"ANTOVA_AI_MODE": "mock"}).items():
        monkeypatch.setenv(name, value)
    with TestClient(app) as client:
        answer = client.post("/v1/answers", json={"question": "Bảo hành?", "context": context, "pages": []})
        risks = client.post("/v1/risk-scans", json={"context": context, "lossCases": [LOSS]})
    assert [[one.name for one in model.models] for model in handed] == [["smartbot"], ["smartbot"]]
    assert (answer.json()["mode"], risks.json()["mode"]) == ("MOCK", "MOCK")


@pytest.mark.parametrize("sb", [
    {"card_data": ["x"]}, {"card_data": [{"text": "x"}], "card_data_info": "done"}, {"card_data": "x"},
])
def test_a_reply_of_another_shape_counts_as_no_answer(sb: dict, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(smartbot, "PAUSES", ())
    body = "data:" + json.dumps({"object": {"sb": sb}})
    with pytest.raises(ModelError):
        bot(lambda _: httpx.Response(200, text=body)).ask("Trả lời", DATA, AnswerOutput)


def test_a_card_whose_text_is_not_text_is_a_bad_reply_and_not_a_crash(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(smartbot, "PAUSES", ())
    body = "data:" + json.dumps({"object": {"sb": {"card_data": [{"text": 5}]}}})
    with pytest.raises(ModelError):
        bot(lambda _: httpx.Response(200, text=body)).ask("Trả lời", DATA, AnswerOutput)
