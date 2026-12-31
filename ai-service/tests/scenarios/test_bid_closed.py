"""The tender has closed: nothing is written and nothing is approved any more, but everything can still be read."""

from datetime import UTC, datetime, timedelta, timezone
from typing import Any

import pytest

from app.errors import ModelTimeout
from app.service import run_service
from tests.agents.helpers import closing
from tests.scenarios.models import FakeLlm
from tests.scenarios.office import ACCEPTED, ALL, bid, outcome, until_closed, without_facts

BID_CLOSED = (409, "BID_CLOSED")
CLOSES = datetime(2090, 1, 15, 2, tzinfo=UTC)
TICK = timedelta(microseconds=1)


def technical_fails(_: str, data: Any) -> None:
    if data.kind == "TECHNICAL":
        raise ModelTimeout("slow")


def saved(storage) -> tuple[list, list]:
    """The newest saved step and every open task, to see that a refused start left nothing behind."""
    runs, saver = storage
    return [step.config for step in saver.list(None, limit=1)], runs.find_running()


@pytest.mark.parametrize("closing_at", [
    None, "", "tomorrow", "2090-01-15", "2090-01-15T09:00:00", "1999-12-31T23:59:59Z", "2100-01-01T00:00:01Z",
])
def test_start_needs_a_real_closing_time(storage, open_office, closing_at: str | None) -> None:
    model, before = FakeLlm(), saved(storage)
    assert open_office(model).post(bid(closingAt=closing_at)).status_code == 422
    assert (model.log, saved(storage)) == ([], before)


def test_start_without_a_closing_time_is_refused(storage, open_office) -> None:
    model, before, wanted = FakeLlm(), saved(storage), bid()
    del wanted["closingAt"]
    assert open_office(model).post(wanted).status_code == 422
    assert (model.log, saved(storage)) == ([], before)


def test_closed_bid_cannot_be_started(storage, open_office) -> None:
    """And once the investor extends it, the same request works, so the refused one left no half-made run."""
    model, before = FakeLlm(), saved(storage)
    office, wanted = open_office(model), bid(*ALL, closingAt=closing(seconds=-1))
    refused = office.post(wanted)
    assert outcome(refused) == BID_CLOSED
    assert "đã đóng" in refused.json()["detail"]["message"]
    assert (model.log, saved(storage)) == ([], before)
    assert outcome(office.post(wanted | {"closingAt": closing()})) == ACCEPTED


def test_closed_bid_takes_no_reply(open_office) -> None:
    """Finance has a question, technical failed, people has a draft, legal was approved. Then the time runs out."""
    model, closes = FakeLlm(before=technical_fails), closing(seconds=2)
    desk = open_office(model).start(*ALL, facts=without_facts(), closingAt=closes)
    assert outcome(desk.reply("APPROVE", agent="legal")) == ACCEPTED
    desk.wait()
    before, spent = desk.view(), len(model.log)
    status = {task["agent"]: task["status"] for task in before["tasks"]}
    assert status == {"finance": "WAITING_USER", "technical": "FAILED", "people": "WAITING_USER", "legal": "DONE"}
    until_closed(closes)

    presses = [("finance", "ANSWER"), ("technical", "RETRY"), ("people", "APPROVE"), ("people", "RETURN"),
               ("legal", "APPROVE")]
    for agent, action in presses:
        response = desk.reply(action, text="Some words", agent=agent)
        assert outcome(response) == BID_CLOSED, (agent, action)
        assert "đã đóng" in response.json()["detail"]["message"]
    assert (desk.wait() and desk.view(), len(model.log)) == (before, spent)
    assert desk.task("people")["draft"] and desk.task("legal")["draft"]


def test_bid_closes_at_the_exact_moment(open_office, monkeypatch) -> None:
    """The only test with a false clock: no real one can be stopped at the last microsecond."""

    class Clock(datetime):
        moment = CLOSES - TICK

        @classmethod
        def now(cls, tz=None) -> datetime:
            return cls.moment.astimezone(tz)

    monkeypatch.setattr(run_service, "datetime", Clock)
    office = open_office(FakeLlm())
    desk = office.start(closingAt=CLOSES.isoformat())
    Clock.moment = CLOSES
    assert outcome(desk.reply("APPROVE")) == BID_CLOSED
    assert outcome(office.post(bid(closingAt=CLOSES.isoformat()))) == BID_CLOSED
    Clock.moment = CLOSES - TICK
    assert outcome(desk.reply("APPROVE")) == ACCEPTED


@pytest.mark.parametrize(("hours", "zone", "expected"), [(1, -11, ACCEPTED), (-1, 14, BID_CLOSED)], ids=["open", "closed"])
def test_time_zone_of_the_closing_time_counts(open_office, hours: int, zone: int, expected: tuple) -> None:
    """The clock on the wall of that zone says the opposite of the truth."""
    moment = datetime.now(UTC) + timedelta(hours=hours)
    office = open_office(FakeLlm())
    wanted = bid(closingAt=moment.astimezone(timezone(timedelta(hours=zone))).isoformat())
    assert outcome(office.post(wanted)) == expected
    if expected == ACCEPTED:
        desk = office.start(closingAt=wanted["closingAt"])
        assert outcome(desk.reply("APPROVE")) == ACCEPTED


def test_closing_time_as_java_writes_it(open_office) -> None:
    """Instant.toString gives nine digits after the second and a Z."""
    assert outcome(open_office(FakeLlm()).post(bid(closingAt="2090-01-15T02:00:00.123456789Z"))) == ACCEPTED
