"""Runs of several agents, in memory and on Postgres."""

import time
from concurrent.futures import ThreadPoolExecutor
from dataclasses import replace
from datetime import UTC, datetime
from threading import Barrier, Event
from typing import Any
from unittest.mock import Mock
from uuid import uuid4

import pytest

from app.errors import ModelTimeout
from app.model.run import RunError, StartRun, TaskStatus, UserReply
from app.service.run_service import RunService
from tests.agents.helpers import Moderator, RecordingLlm, request, wait_idle

ALL = ("finance", "technical", "people", "legal")


def begin(service: RunService, wanted: StartRun):
    return wait_idle(service, service.start_run(wanted).id, wanted.company_id)


def test_four_agents_run_to_approval(open_service) -> None:
    service, wanted = open_service(RecordingLlm()), request(*ALL)
    run = begin(service, wanted)
    assert {task.agent: task.status for task in run.tasks} == dict.fromkeys(ALL, "WAITING_USER")
    for agent in ALL:
        service.reply(run.id, wanted.company_id, agent, UserReply(action="APPROVE", version=1))
    done = wait_idle(service, run.id, wanted.company_id)
    assert {task.status for task in done.tasks} == {"DONE"}


def test_agents_work_at_the_same_time(open_service) -> None:
    together = Barrier(4, timeout=5)
    model = RecordingLlm(lambda kind, data: together.wait() if kind == "write" and not data.brief.previous else None)
    run = begin(open_service(model), request(*ALL))
    assert {task.status for task in run.tasks} == {"WAITING_USER"}


def test_one_failure_does_not_stop_the_others(open_service) -> None:
    def fail_legal(_, data) -> None:
        if data.kind == "COVER_LETTER":
            raise ModelTimeout("slow")
        if data.kind == "PERSONNEL":
            raise ValueError("bug")

    run = begin(open_service(RecordingLlm(fail_legal)), request(*ALL))
    tasks = {task.agent: (task.status, task.error) for task in run.tasks}
    assert tasks["legal"] == ("FAILED", "MODEL_TIMEOUT")
    assert tasks["people"] == ("FAILED", "INTERNAL_ERROR")
    assert tasks["finance"] == tasks["technical"] == ("WAITING_USER", None)


def test_errors_are_logged_without_the_bid(open_service, caplog: pytest.LogCaptureFixture) -> None:
    def fail(_, data) -> None:
        raise ValueError(data.context.tender.name)

    wanted = request()
    begin(open_service(RecordingLlm(fail)), wanted)
    assert "ValueError" in caplog.text
    assert wanted.tender.name not in caplog.text


def test_other_company_sees_nothing_and_changes_nothing(open_service) -> None:
    service, wanted = open_service(RecordingLlm()), request()
    run = begin(service, wanted)
    with pytest.raises(RunError, match="RUN_NOT_FOUND"):
        service.get_run(run.id, uuid4())
    with pytest.raises(RunError, match="RUN_NOT_FOUND"):
        service.reply(run.id, uuid4(), "finance", UserReply(action="APPROVE", version=1))
    assert service.get_run(run.id, wanted.company_id) == run


def test_repository_filters_every_query_by_company(open_service, storage) -> None:
    runs, wanted = storage[0], request()
    run = begin(open_service(RecordingLlm()), wanted)
    assert runs.find_run(run.id, uuid4()) is None
    assert runs.find_tasks(run.id, uuid4()) == []
    assert not runs.claim_task(run.id, uuid4(), "finance", 1, TaskStatus.WAITING_USER)
    assert runs.claim_task(run.id, wanted.company_id, "finance", 1, TaskStatus.WAITING_USER)


def test_two_equal_replies_run_once(open_service) -> None:
    model = RecordingLlm()
    service, wanted = open_service(model), request()
    run = begin(service, wanted)
    before, together = len(model.calls), Barrier(8)

    def send(_) -> str:
        together.wait()
        try:
            service.reply(run.id, wanted.company_id, "finance", UserReply(action="RETURN", version=1, text="Shorter"))
        except RunError as error:
            return error.code
        return "ACCEPTED"

    with ThreadPoolExecutor(8) as pool:
        results = list(pool.map(send, range(8)))
    after = wait_idle(service, run.id, wanted.company_id)
    assert results.count("ACCEPTED") == 1
    assert set(results) <= {"ACCEPTED", "WRONG_STATE", "DRAFT_CHANGED"}
    assert after.tasks[0].version == 2
    assert model.calls[before:] == ["write", "review"]


def test_reply_while_working_and_second_start_are_refused(open_service) -> None:
    release = Event()
    service, wanted = open_service(RecordingLlm(lambda *_: release.wait(5) and None)), request("finance", "legal")
    run = service.start_run(wanted)
    try:
        with pytest.raises(RunError, match="WRONG_STATE"):
            service.reply(run.id, wanted.company_id, "finance", UserReply(action="APPROVE", version=1))
        with pytest.raises(RunError, match="ALREADY_RUNNING"):
            service.start_run(wanted)
        with pytest.raises(RunError, match="AGENT_NOT_FOUND"):
            service.reply(run.id, wanted.company_id, "people", UserReply(action="APPROVE", version=1))
    finally:
        release.set()
    wait_idle(service, run.id, wanted.company_id)


def test_stopped_service_leaves_work_for_the_next_one(open_service) -> None:
    writing, release, wanted = Event(), Event(), request()

    def hold(*_) -> None:
        writing.set()
        release.wait(5)

    first = open_service(RecordingLlm(hold))
    run = first.start_run(wanted)
    assert writing.wait(5)
    with ThreadPoolExecutor(1) as pool:
        closing = pool.submit(first.close)
        while not first._stopping.is_set():
            pass
        release.set()
        closing.result(5)
    assert first.get_run(run.id, wanted.company_id).tasks[0].status == "RUNNING"

    model = RecordingLlm()
    second = open_service(model)
    second.continue_unfinished()
    assert wait_idle(second, run.id, wanted.company_id).tasks[0].status == "WAITING_USER"
    assert model.calls_for(wanted) == ["review", "write", "review"]


def test_work_from_another_mode_is_not_mixed(open_service) -> None:
    service, wanted = open_service(RecordingLlm()), request()
    run = begin(service, wanted)
    other = open_service(RecordingLlm(), "API")
    with pytest.raises(RunError, match="MODE_CHANGED"):
        other.reply(run.id, wanted.company_id, "finance", UserReply(action="APPROVE", version=1))


def finance_requirement(wanted: StartRun):
    return next(item for item in wanted.requirements if item.group == "tai_chinh")


def test_a_run_is_not_started_when_the_moderator_finds_an_order_in_the_tender(open_service) -> None:
    wanted = request("finance")
    first = finance_requirement(wanted)
    finding = {"rule": "instruction_in_document", "page": first.page, "quote": first.quote}
    model = RecordingLlm()
    with pytest.raises(RunError) as error:
        open_service(model, moderator=Moderator(finding)).start_run(wanted)
    assert [(p.code.value, p.page) for p in error.value.problems] == [("INSTRUCTION_IN_DOCUMENT", first.page)]
    assert model.calls == []


def test_the_moderator_reads_once_and_only_what_the_chosen_agents_read(open_service) -> None:
    moderator = Moderator()
    wanted = request("finance", "people", notes=["Ghi chú riêng của công ty"])
    service = open_service(RecordingLlm(), moderator=moderator)
    wait_idle(service, service.start_run(wanted).id, wanted.company_id)
    [(_, data)] = moderator.asked
    sent = data.model_dump_json()
    assert {page.page for page in data.pages} == {20, 22, 30}
    assert "Ghi chú riêng" not in sent
    assert all(fact.name not in sent for fact in wanted.facts)


def test_a_run_starts_when_the_moderator_fails(open_service) -> None:
    wanted = request("finance")
    service = open_service(RecordingLlm(), moderator=Moderator(error=ModelTimeout("too slow")))
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)
    assert [task.status for task in run.tasks] == ["WAITING_USER"]


def test_the_input_of_each_agent_is_checked_once_when_a_run_starts(open_service, monkeypatch: pytest.MonkeyPatch) -> None:
    service = open_service(RecordingLlm())
    checked: list[int] = []
    team = service._team
    monkeypatch.setattr(service, "_team", replace(team, check_input=lambda context, notes: checked.append(1) or []))
    wanted = request(*ALL)
    wait_idle(service, service.start_run(wanted).id, wanted.company_id)
    assert len(checked) == len(ALL)


def test_a_run_opened_twice_under_the_id_the_backend_chose_is_one_run(open_service) -> None:
    model = RecordingLlm()
    service, wanted = open_service(model), request("finance")
    chosen = wanted.model_copy(update={"run_id": uuid4()})

    first = wait_idle(service, service.start_run(chosen).id, chosen.company_id)
    asked = len(model.calls_for(chosen))
    again = service.start_run(chosen)

    assert first.id == again.id == chosen.run_id
    # The second call found the run and started nothing: same draft, same version, no new call to the model.
    assert again.tasks[0].draft == first.tasks[0].draft and again.tasks[0].version == first.tasks[0].version
    assert not again.busy and len(model.calls_for(chosen)) == asked


def test_two_requests_at_once_for_the_same_run_open_it_once(open_service) -> None:
    """A double click: the backend sends the id again while the orchestrator still plans the first request."""
    planning, go_on = Event(), Event()

    def hold(kind: str, _: Any) -> None:
        if kind == "plan":
            planning.set()
            assert go_on.wait(5)

    orchestrator = RecordingLlm(hold)
    service = open_service(RecordingLlm(), orchestrator=orchestrator)
    wanted = request("finance", "technical").model_copy(update={"run_id": uuid4()})
    with ThreadPoolExecutor(2) as pool:
        first = pool.submit(service.start_run, wanted)
        assert planning.wait(5)
        second = pool.submit(service.start_run, wanted)
        time.sleep(0.2)  # enough for the second request to start planning too, if nothing holds it back
        go_on.set()
        opened = first.result(), second.result()

    assert {run.id for run in opened} == {wanted.run_id}
    run = wait_idle(service, wanted.run_id, wanted.company_id)
    assert [(task.status, task.error) for task in run.tasks] == [(TaskStatus.WAITING_USER, None)] * 2
    assert orchestrator.calls.count("plan") == 1


def test_a_database_that_blinks_after_the_run_is_saved_does_not_leave_it_without_workers(
    open_service, storage, monkeypatch: pytest.MonkeyPatch,
) -> None:
    """The run is there, so the backend gets it back when it asks again. Its agents must be at work by then."""
    service = open_service(RecordingLlm())
    wanted = request("finance").model_copy(update={"run_id": uuid4()})
    with monkeypatch.context() as broken:
        broken.setattr(storage[0], "find_tasks", Mock(side_effect=ConnectionError))
        with pytest.raises(ConnectionError):
            service.start_run(wanted)

    service.start_run(wanted)
    assert wait_idle(service, wanted.run_id, wanted.company_id).tasks[0].status == TaskStatus.WAITING_USER


def test_a_mistake_in_writing_the_log_does_not_leave_an_agent_working(open_service) -> None:
    service, wanted = open_service(RecordingLlm()), request("finance")
    service._events.add = Mock(side_effect=TypeError("not a JSON value"))
    assert begin(service, wanted).tasks[0].status == TaskStatus.WAITING_USER


def test_a_refused_request_does_not_hold_back_the_next_one_for_the_same_run(open_service) -> None:
    service = open_service(RecordingLlm())
    wanted = request("finance").model_copy(update={"run_id": uuid4()})
    closed = wanted.model_copy(update={"closing_at": datetime.now(UTC)})
    with pytest.raises(RunError, match="BID_CLOSED"):
        service.start_run(closed)
    assert service.start_run(wanted).id == wanted.run_id


def test_an_id_that_another_company_uses_is_refused_and_their_run_is_untouched(open_service) -> None:
    service, theirs = open_service(RecordingLlm()), request("finance")
    theirs = theirs.model_copy(update={"run_id": uuid4()})
    before = wait_idle(service, service.start_run(theirs).id, theirs.company_id)
    ours = request("finance").model_copy(update={"run_id": theirs.run_id})

    with pytest.raises(RunError, match="WRONG_STATE"):
        service.start_run(ours)

    after = service.get_run(theirs.run_id, theirs.company_id)
    assert after.tasks[0].draft == before.tasks[0].draft and after.tasks[0].status == "WAITING_USER"
    with pytest.raises(RunError, match="RUN_NOT_FOUND"):
        service.get_run(theirs.run_id, ours.company_id)
