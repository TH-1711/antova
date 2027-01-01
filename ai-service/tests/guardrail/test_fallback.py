"""The next model answers when one fails or is slow, inside the time the backend waits."""

import logging
import time
from typing import ClassVar

import httpx
import pytest
from pydantic import BaseModel

from app.config import Settings, load_settings
from app.core.labels import Label, Purpose
from app.errors import ModelError, ModelTimeout
from app.llm import fallback
from app.llm.client import TIMEOUT, ClaudeLlm
from app.llm.fallback import claude_models, with_fallback


class Reply(BaseModel):
    data_label: ClassVar[Label] = Label.PUBLIC
    sent_for: ClassVar[Purpose] = Purpose.EXTRACT

    answer: str


class Model:
    def __init__(self, name: str, error: Exception | None = None, seconds: float = 0) -> None:
        self.name, self.error, self.seconds = name, error, seconds
        self.asked = 0

    def ask(self, instructions: str, data: BaseModel, output: type[Reply]) -> Reply:
        self.asked += 1
        time.sleep(self.seconds)
        if self.error:
            raise self.error
        return output(answer=self.name)


def ask(*models: object) -> str:
    return with_fallback(models).ask("Write", Reply(answer="secret content"), Reply).answer


def test_first_good_model_answers() -> None:
    unused = Model("c")
    assert ask(Model("a", ModelError("x")), Model("b"), unused) == "b"
    assert unused.asked == 0


def test_slow_model_is_replaced_in_time(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(fallback, "TOTAL_SECONDS", 0.4)
    monkeypatch.setattr(fallback, "RESERVED_SECONDS", 0.2)
    assert ask(Model("slow", seconds=2), Model("b")) == "b"
    started = time.monotonic()
    with pytest.raises(ModelTimeout):
        ask(Model("slow", seconds=2), Model("slow too", seconds=2))
    assert time.monotonic() - started < 1


def test_last_error_is_kept_and_bugs_are_not_hidden() -> None:
    with pytest.raises(ModelError, match="last"):
        ask(Model("a", ModelTimeout("first")), Model("b", ModelError("last")))
    with pytest.raises(KeyError):
        ask(Model("a", KeyError("bug")), Model("b"))
    with pytest.raises(ValueError, match="at least one"):
        with_fallback([])


def test_time_stays_under_what_the_backend_waits() -> None:
    assert fallback.TOTAL_SECONDS < 60
    # One model alone keeps its own timeout, as before.
    assert TIMEOUT.read < fallback.TOTAL_SECONDS


def test_log_has_model_tokens_and_time_but_no_content(caplog: pytest.LogCaptureFixture) -> None:
    body = {"stop_reason": "end_turn", "model": "claude-x", "usage": {"input_tokens": 120, "output_tokens": 8},
            "content": [{"type": "text", "text": '{"answer": "secret reply"}'}]}
    claude = ClaudeLlm(Settings(mode="api", api_key="key", foreign_model=True), httpx.MockTransport(lambda _: httpx.Response(200, json=body)))
    with caplog.at_level(logging.INFO):
        assert ask(Model("a", ModelError("x")), claude) == "secret reply"
    assert "model=a outcome=ModelError" in caplog.text
    assert "model=claude-x input_tokens=120 output_tokens=8 seconds=" in caplog.text
    assert "secret" not in caplog.text


def test_settings_list_fallback_models_in_order() -> None:
    env = {"ANTOVA_AI_MODE": "api", "ANTOVA_LLM_API_KEY": "key", "ANTOVA_LLM_MODEL": "a"}
    assert load_settings(env).fallback_models == ()
    settings = load_settings(env | {"ANTOVA_LLM_FALLBACK_MODELS": " b, a,,c "})
    llm = claude_models(settings)
    assert [model.name for model in llm.models] == ["a", "b", "c"]
    llm.close()
