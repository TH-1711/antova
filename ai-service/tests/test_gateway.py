"""The gateway: input limit, retries and what is logged, with a fake transport and no network."""

import json
import time
from collections.abc import Iterator

import httpx
import pytest
from fastapi.testclient import TestClient

from app.config import Settings, SmartBotKeys
from app.errors import ModelError, ModelTimeout
from app.llm import gateway, smartbot
from app.llm.client import ClaudeLlm
from app.llm.deps import get_llm
from app.llm.smartbot import SmartBotLlm
from app.main import app
from app.requirements.schemas import ExtractionRequest
from app.shared import Page
from tests.test_llm import ExtractionOutput


def packet(content: str) -> ExtractionRequest:
    return ExtractionRequest(tender_code="IB2500123456", pages=[Page(page=1, text=content)])


DATA = packet("Nội dung mật của hồ sơ")
USAGE = {"input_tokens": 120, "output_tokens": 8}


class Records:
    def __init__(self) -> None:
        self.rows: list[gateway.CallRecord] = []

    def save(self, record: gateway.CallRecord) -> None:
        self.rows.append(record)

    @property
    def outcomes(self) -> list[str]:
        return [row.outcome for row in self.rows]


@pytest.fixture
def records() -> Iterator[Records]:
    log = Records()
    gateway.use_log(log)
    yield log
    gateway.use_log(None)


def done(text: str = '{"requirements": []}', stop_reason: str = "end_turn") -> httpx.Response:
    return httpx.Response(200, json={"stop_reason": stop_reason, "model": "claude-x", "usage": USAGE,
                                     "content": [{"type": "text", "text": text}]})


class Server:
    """Gives the replies in order, the last one from then on."""

    def __init__(self, *replies: httpx.Response | type[httpx.HTTPError]) -> None:
        self.replies, self.requests = list(replies), []

    def __call__(self, request: httpx.Request) -> httpx.Response:
        self.requests.append(request)
        reply = self.replies.pop(0) if len(self.replies) > 1 else self.replies[0]
        if isinstance(reply, type):
            raise reply("lỗi giả", request=request)
        return reply


def ask(server: Server, data: ExtractionRequest = DATA) -> ExtractionOutput:
    llm = ClaudeLlm(Settings(mode="api", api_key="khoa-gia", foreign_model=True), httpx.MockTransport(server))
    return llm.ask("Trích", data, ExtractionOutput)


@pytest.mark.parametrize(("problem", "kind"), [
    (httpx.Response(429), "http_429"), (httpx.Response(529), "http_529"), (httpx.Response(503), "http_503"),
    (httpx.ConnectError, "connection"), (httpx.RemoteProtocolError, "connection"),
])
def test_passing_problem_is_tried_again(records: Records, problem: object, kind: str) -> None:
    server = Server(problem, done())
    assert ask(server).requirements == []
    assert len(server.requests) == 2
    assert records.outcomes == [kind, "ok"]
    # The retry only gets the time that is left, never more than one request had.
    assert server.requests[1].extensions["timeout"]["read"] <= 45


def test_gives_up_after_two_retries(records: Records) -> None:
    server = Server(httpx.Response(500))
    with pytest.raises(ModelError, match="gặp lỗi"):
        ask(server)
    assert len(server.requests) == 3
    assert records.outcomes == ["http_500"] * 3


@pytest.mark.parametrize(("problem", "kind", "error"), [
    (httpx.Response(401), "http_401", ModelError), (httpx.Response(413), "http_413", ModelError),
    (done(stop_reason="refusal"), "refusal", ModelError), (done(stop_reason="max_tokens"), "max_tokens", ModelError),
    (done("{}"), "bad_output", ModelError), (httpx.ReadTimeout, "timeout", ModelTimeout),
])
def test_lasting_problem_is_not_tried_again(records: Records, problem: object, kind: str, error: type) -> None:
    server = Server(problem, done())
    with pytest.raises(error):
        ask(server)
    assert len(server.requests) == 1
    assert records.outcomes == [kind]


def test_no_retry_when_the_caller_is_about_to_stop_waiting(records: Records) -> None:
    server = Server(httpx.Response(529), done())
    with gateway.until(time.monotonic() + gateway.MIN_RETRY_SECONDS - 1), pytest.raises(ModelError):
        ask(server)
    assert len(server.requests) == 1


def test_no_retry_when_the_server_asks_to_wait_too_long(records: Records) -> None:
    server = Server(httpx.Response(429, headers={"retry-after": "120"}), done())
    with pytest.raises(ModelError, match="quá tải"):
        ask(server)
    assert len(server.requests) == 1


def test_log_has_the_tokens_but_not_the_content(records: Records) -> None:
    ask(Server(done()))
    row = records.rows[0]
    assert (row.model, row.input_tokens, row.output_tokens, row.outcome) == ("claude-x", 120, 8, "ok")
    assert "mật" not in repr(row)


def test_broken_log_does_not_break_the_call() -> None:
    class Broken:
        def save(self, record: gateway.CallRecord) -> None:
            raise OSError("đĩa đầy")

    gateway.use_log(Broken())
    try:
        assert ask(Server(done())).requirements == []
    finally:
        gateway.use_log(None)


def test_too_long_input_is_refused_before_it_is_sent(records: Records) -> None:
    server = Server(done())
    with pytest.raises(ModelError, match=r"65\.000 token"):
        ask(server, packet("a " * gateway.MAX_INPUT_TOKENS))
    assert server.requests == []
    assert records.outcomes == ["input_too_long"]


def test_smartbot_retries_alone(records: Records, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(smartbot, "PAUSES", (0, 0))
    server = Server(httpx.Response(503))
    llm = SmartBotLlm(SmartBotKeys("a", "b", "c", "d"), 30, httpx.MockTransport(server))
    with pytest.raises(ModelError):
        llm.ask("Trích", DATA, ExtractionOutput)
    assert len(server.requests) == 3
    assert records.outcomes == ["SmartBotUnavailable"] * 3
    assert {row.model for row in records.rows} == {"smartbot"}


def _long_tender() -> list[dict]:
    """60 pages in each chapter that is read, far more than 65.000 tokens together."""
    body = "\n".join(f"Nội dung yêu cầu số {n} mà nhà thầu phải đáp ứng đầy đủ." for n in range(60))
    pages = []
    for chapter in ("II", "III", "V"):
        for index in range(60):
            title = f"Chương {chapter}. TIÊU ĐỀ LỚN\n" if index == 0 else ""
            pages.append({"page": len(pages) + 1, "text": title + body})
    return pages


def test_long_tender_is_cut_into_parts_that_all_pass(client: TestClient, records: Records) -> None:
    pages = _long_tender()
    assert sum(len(page["text"]) for page in pages) > gateway.MAX_INPUT_TOKENS * gateway.CHARS_PER_TOKEN

    def handler(request: httpx.Request) -> httpx.Response:
        schema = json.loads(request.content)["output_config"]["format"]["schema"]
        if "fixes" in schema["properties"]:
            return done('{"fixes": []}')
        found = {"name": "Bảo hành", "group": "bao_hanh", "metric": "warranty_period", "op": ">=", "value": 12,
                 "unit": "thang", "applies_to": [], "documents": [], "left_blank": False, "page": 1,
                 "quote": "Nội dung yêu cầu số 1 mà nhà thầu"}
        return done(json.dumps({"criteria": [found]}))

    llm = ClaudeLlm(Settings(mode="api", api_key="khoa-gia", foreign_model=True), httpx.MockTransport(handler))
    app.dependency_overrides[get_llm] = lambda: llm
    response = client.post("/v1/requirement-extractions", json={"tenderCode": "IB1", "pages": pages})
    assert response.status_code == 200, response.text
    assert "input_too_long" not in records.outcomes
    assert len(records.rows) > 1
