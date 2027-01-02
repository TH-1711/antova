"""The log of a run: what is written down while agents work, in what order, and who may read it."""

import json
from collections.abc import Callable
from typing import Any

import psycopg
import pytest
from fastapi.testclient import TestClient
from langgraph.checkpoint.memory import InMemorySaver

from app.embedding.laws import Law
from app.embedding.store import MemoryIndex
from app.errors import ModelTimeout
from app.model.event import EventKind, RunEvent
from app.model.run import RunError, UserReply
from app.repositories.event_repository import EventLog, MemoryEvents, PostgresEvents
from app.repositories.run_repository import MemoryRuns, PostgresRuns
from app.service.run_service import RunService
from tests.agents.helpers import RecordingLlm, closing, law_tools, request, sample, wait_idle

STEPS = ["COLLECT", "WRITE", "CHECK", "REVIEW"]
OpenLogged = Callable[..., RunService]


@pytest.fixture
def open_logged(storage: tuple[Any, Any]) -> Any:
    """A service whose log lives where its runs live: in memory, or in the same Postgres."""
    services = []

    def open_one(model: Any, mode: Any = "MOCK", remote: Any = None, events: EventLog | None = None) -> RunService:
        runs = storage[0]
        log = events or (PostgresEvents(runs._pool) if isinstance(runs, PostgresRuns) else MemoryEvents())
        gateway = remote or (law_tools() if mode == "API" else None)
        services.append(RunService(mode, {"fast": model, "smart": model}, *storage, None, gateway, events=log))
        return services[-1]

    yield open_one
    for service in services:
        service.close()


def events_of(service: RunService, run: Any, wanted: Any, after: int = 0) -> list[RunEvent]:
    return service.events(run.id, wanted.company_id, after, 500).events


def steps_of(events: list[RunEvent]) -> list[str]:
    return [f"{event.kind}:{event.data['step']}" for event in events if "step" in event.data]


def test_one_agent_leaves_its_whole_path_in_order(open_logged: OpenLogged) -> None:
    service, wanted = open_logged(RecordingLlm()), request("finance")
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)

    events = events_of(service, run, wanted)

    assert [event.seq for event in events] == sorted({event.seq for event in events})
    assert (events[0].kind, events[0].actor, events[0].data) == ("RUN_STARTED", "orchestrator", {"agents": ["finance"]})
    assert (events[-1].kind, events[-1].actor) == ("USER_ASKED", "finance")
    assert events[-1].data["interaction"] == "DECISION" and events[-1].data["actions"] == ["APPROVE", "RETURN"]
    # Every step that started also finished, and the first pass goes through the four steps in order.
    steps = steps_of(events)
    assert steps[:8] == [f"{edge}:{step}" for step in STEPS for edge in ("STEP_STARTED", "STEP_FINISHED")]
    assert steps.count("STEP_STARTED:WRITE") == steps.count("STEP_FINISHED:WRITE")


def test_every_tool_the_agent_ran_is_a_line_with_how_it_ended(open_logged: OpenLogged) -> None:
    service, wanted = open_logged(RecordingLlm()), request("finance")
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)

    tools = [event for event in events_of(service, run, wanted) if event.kind == EventKind.TOOL_CALLED]

    assert [tool.data["tool"] for tool in tools[:3]] == ["list_missing_kinds", "list_expired", "rank_contracts"]
    assert {tool.data["outcome"] for tool in tools} == {"ok"}
    assert {tool.actor for tool in tools} == {"finance"}


def test_each_line_says_in_words_what_happened(open_logged: OpenLogged) -> None:
    service, wanted = open_logged(RecordingLlm()), request("finance")
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)

    words = {event.kind + str(event.data.get("step", "")): event.text for event in events_of(service, run, wanted)}

    assert words["RUN_STARTED"] == "Mở lượt soạn, giao việc cho Tài chính."
    assert words["STEP_STARTEDWRITE"] == "Tài chính bắt đầu viết bản nháp."
    assert words["STEP_FINISHEDCHECK"] == "Tài chính đã xong kiểm bản nháp."
    assert words["TOOL_CALLED"].startswith("Tài chính gọi tool ")
    assert words["USER_ASKED"] == "Tài chính chờ người dùng quyết định về bản nháp số 1."


def test_the_reader_gets_only_what_is_newer_than_what_it_has(open_logged: OpenLogged) -> None:
    service, wanted = open_logged(RecordingLlm()), request("finance")
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)
    first = service.events(run.id, wanted.company_id, 0, 3)

    rest = service.events(run.id, wanted.company_id, first.next, 500)

    assert len(first.events) == 3 and first.next == first.events[-1].seq
    assert rest.events and min(event.seq for event in rest.events) > first.next
    # Nothing new: the reader keeps its place.
    assert service.events(run.id, wanted.company_id, rest.next, 500).model_dump() == {"events": [], "next": rest.next}


def test_a_reply_and_the_approval_are_written_down(open_logged: OpenLogged) -> None:
    service, wanted = open_logged(RecordingLlm()), request("finance")
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)
    seen = service.events(run.id, wanted.company_id, 0, 500).next

    service.reply(run.id, wanted.company_id, "finance", UserReply(action="APPROVE", version=1))
    wait_idle(service, run.id, wanted.company_id)

    new = events_of(service, run, wanted, seen)
    assert [(event.kind, event.actor) for event in new] == [("USER_REPLIED", "user"), ("TASK_DONE", "finance")]
    assert new[0].data == {"agent": "finance", "action": "APPROVE", "version": 1}
    assert new[0].text == "Người dùng duyệt bản nháp của Tài chính."


def test_questions_and_a_failure_are_written_down(open_logged: OpenLogged) -> None:
    def fail_legal(_, data) -> None:
        if data.kind == "COVER_LETTER":
            raise ModelTimeout("slow")

    service, wanted = open_logged(RecordingLlm(fail_legal)), request("finance", "legal", facts=[])
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)

    last = {event.actor: event for event in events_of(service, run, wanted)}

    assert (last["finance"].kind, last["finance"].data["interaction"]) == ("USER_ASKED", "ANSWER")
    assert last["finance"].data["questions"] >= 1 and "hỏi người dùng" in last["finance"].text
    assert (last["legal"].kind, last["legal"].data) == ("TASK_FAILED", {"error": "MODEL_TIMEOUT"})
    assert last["legal"].text == "Pháp chế dừng vì lỗi: AI trả lời quá lâu."
    # The step that broke started and never finished.
    legal = steps_of([event for event in events_of(service, run, wanted) if event.actor == "legal"])
    assert legal.count("STEP_STARTED:WRITE") == legal.count("STEP_FINISHED:WRITE") + 1


def test_a_tool_of_an_mcp_server_that_fails_is_written_down_and_the_agent_goes_on() -> None:
    class Down(MemoryIndex):
        def laws(self, codes: set[str]) -> list[Law]:
            raise psycopg.OperationalError("refused")

    citing = {"group": "hop_le", "name": "Tư cách hợp lệ", "page": 12, "condition": "x",
              "quote": "Theo Nghị định số 24/2024/NĐ-CP"}
    wanted = request("legal", requirements=[*sample()["requirements"], citing])
    model, log = RecordingLlm(), MemoryEvents()
    service = RunService("API", {"fast": model, "smart": model}, MemoryRuns(), InMemorySaver(), None,
                         law_tools(Down()), events=log)
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)
    service.close()

    tools = {event.data["tool"]: event for event in events_of(service, run, wanted) if event.kind == "TOOL_CALLED"}

    assert tools["law_validity"].data["outcome"] == "TOOL_FAILED" and tools["law_validity"].data["server"] == "laws"
    assert tools["law_validity"].text == "Pháp chế gọi tool law_validity: lỗi TOOL_FAILED."
    assert "server" not in tools["list_expired"].data
    assert run.tasks[0].status == "WAITING_USER"


def test_the_log_holds_no_draft_no_quote_and_no_company_data(open_logged: OpenLogged) -> None:
    service, wanted = open_logged(RecordingLlm()), request("finance")
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)

    written = json.dumps([event.model_dump(mode="json") for event in events_of(service, run, wanted)], ensure_ascii=False)

    assert run.tasks[0].draft and run.tasks[0].draft[:40] not in written
    for requirement in wanted.requirements:
        assert requirement.quote not in written
    for fact in wanted.facts:
        assert fact.name not in written


def test_another_company_reads_nothing(open_logged: OpenLogged) -> None:
    service, wanted = open_logged(RecordingLlm()), request("finance")
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)

    with pytest.raises(RunError, match="RUN_NOT_FOUND"):
        service.events(run.id, request("finance").company_id, 0, 500)


def test_a_log_that_cannot_be_written_does_not_stop_the_agent(caplog: pytest.LogCaptureFixture) -> None:
    class Broken(MemoryEvents):
        def add(self, *args: Any, **more: Any) -> None:
            raise psycopg.OperationalError("connection to 10.0.0.9 refused")

    model, wanted = RecordingLlm(), request("finance")
    service = RunService("MOCK", {"fast": model, "smart": model}, MemoryRuns(), InMemorySaver(), events=Broken())
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)
    service.close()

    assert run.tasks[0].status == "WAITING_USER" and run.tasks[0].draft
    assert "OperationalError" in caplog.text and "10.0.0.9" not in caplog.text


def test_the_log_is_read_over_http_in_the_shape_the_backend_expects(client: TestClient, monkeypatch: pytest.MonkeyPatch) -> None:
    company = sample() | {"companyId": "00000000-0000-4000-8000-0000000000aa", "bidId": "00000000-0000-4000-8000-0000000000bb"}
    started = client.post("/v1/agent-runs", json=company | {"closingAt": closing(), "agents": ["finance"]})
    run_id = started.json()["id"]
    for _ in range(500):
        if not client.get(f"/v1/agent-runs/{run_id}", params={"companyId": company["companyId"]}).json()["busy"]:
            break

    read = client.get(f"/v1/agent-runs/{run_id}/events", params={"companyId": company["companyId"], "after": 0})
    other = client.get(f"/v1/agent-runs/{run_id}/events", params={"companyId": "00000000-0000-4000-8000-0000000000cc"})

    assert read.status_code == 200 and set(read.json()) == {"events", "next"}
    assert set(read.json()["events"][0]) == {"seq", "at", "actor", "kind", "text", "data"}
    assert read.json()["next"] == read.json()["events"][-1]["seq"]
    assert (other.status_code, other.json()["detail"]["code"]) == (404, "RUN_NOT_FOUND")
    assert client.get(f"/v1/agent-runs/{run_id}/events", params={"companyId": company["companyId"], "after": -1}).status_code == 422
