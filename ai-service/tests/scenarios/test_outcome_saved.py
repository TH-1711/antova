"""The work of an agent is done, but the database refuses the outcome. Fast tests; the real outage is elsewhere."""

from threading import Event, Thread

import pytest
from psycopg import OperationalError

from app.errors import ModelTimeout
from app.service import run_service
from tests.scenarios.models import FakeLlm


def refuse(storage, monkeypatch: pytest.MonkeyPatch, times: int) -> Event:
    """The first saves of an outcome fail. The event is set when the first one did."""
    save, refused, left = storage[0].finish_task, Event(), [None] * times

    def finish_task(task) -> None:
        if left:
            left.pop()
            refused.set()
            raise OperationalError("the connection is lost")
        save(task)

    monkeypatch.setattr(storage[0], "finish_task", finish_task)
    return refused


@pytest.mark.parametrize("fails", [False, True], ids=["draft ready", "agent failed"])
def test_outcome_is_offered_until_the_database_takes_it(storage, open_office, monkeypatch, fails: bool) -> None:
    """Giving up after one attempt would show 'still working' until somebody restarts the service."""
    monkeypatch.setattr(run_service, "SAVE_AGAIN_SECONDS", 0.02)
    refused = refuse(storage, monkeypatch, times=5)

    def before(*_: object) -> None:
        if fails:
            raise ModelTimeout("slow")

    model = FakeLlm(before=before)
    desk = open_office(model).start()
    assert refused.is_set()
    expected = ("FAILED", "MODEL_TIMEOUT") if fails else ("WAITING_USER", None)
    assert (desk.task()["status"], desk.task()["error"]) == expected
    assert len(model.calls_for(desk.tender)) == (1 if fails else 4), "only the saving is repeated, not the work"


def test_waiting_for_the_database_does_not_block_a_stop(storage, open_office, monkeypatch) -> None:
    monkeypatch.setattr(run_service, "SAVE_AGAIN_SECONDS", 8)
    with monkeypatch.context() as away:
        refused = refuse(storage, away, times=100)
        desk = open_office(FakeLlm()).begin()
        assert refused.wait(5)
        stopping = Thread(target=desk.office.service.close, daemon=True)
        stopping.start()
        stopping.join(4)
        assert not stopping.is_alive(), "the service refuses to stop"
    model = FakeLlm()
    later = desk.at(open_office(model))
    later.office.service.continue_unfinished()
    assert later.wait()["status"] == "WAITING_USER"
    assert model.calls_for(desk.tender) == [], "the finished draft is not paid for again"
