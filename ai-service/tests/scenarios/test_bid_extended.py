"""The investor moves the closing time while the team is at work, and the backend passes it on with a reply."""

import pytest

from tests.agents.helpers import closing
from tests.scenarios.models import FakeLlm, HeldCall
from tests.scenarios.office import ACCEPTED, SECTIONS, Desk, bid, outcome, until_closed

BID_CLOSED = (409, "BID_CLOSED")
LOOP = ["write", "review"]


def test_extension_counts_at_once_and_for_the_whole_team(open_office) -> None:
    desk = open_office(FakeLlm()).start("finance", "legal")
    assert outcome(desk.close_bid()) == BID_CLOSED
    assert outcome(desk.reply("APPROVE", closingAt=closing())) == ACCEPTED
    assert outcome(desk.reply("APPROVE", agent="legal")) == ACCEPTED
    assert (desk.wait()["status"], desk.task("legal")["status"]) == ("DONE", "DONE")


def test_earlier_closing_time_counts_for_the_whole_team(open_office) -> None:
    """Also after a restart, and also for the agent whose reply did not carry the new time."""
    desk = open_office(FakeLlm()).start("finance", "legal")
    before = desk.view()
    assert outcome(desk.close_bid()) == BID_CLOSED
    assert outcome(desk.reply("APPROVE", agent="legal")) == BID_CLOSED
    desk.office.service.close()
    later = desk.at(open_office(FakeLlm()))
    assert outcome(later.reply("RETURN", text="Shorter", agent="legal")) == BID_CLOSED
    assert later.view() == before


@pytest.mark.parametrize("closed", [False, True], ids=["close it", "open it"])
def test_another_company_cannot_move_the_closing_time(open_office, closed: bool) -> None:
    desk = open_office(FakeLlm()).start()
    if closed:
        desk.close_bid()
    stranger = Desk(desk.office, bid(), desk.run_id)
    moved = closing() if closed else closing(seconds=-1)
    assert outcome(stranger.reply("APPROVE", closingAt=moved)) == (404, "RUN_NOT_FOUND")
    assert outcome(desk.reply("APPROVE")) == (BID_CLOSED if closed else ACCEPTED)


@pytest.mark.parametrize("closing_at", ["2090-01-15T09:00:00", "9999-12-31T23:59:59Z", "soon"])
def test_unreadable_closing_time_in_a_reply_changes_nothing(open_office, closing_at: str) -> None:
    desk = open_office(FakeLlm()).start()
    before = desk.view()
    assert desk.reply("APPROVE", closingAt=closing_at).status_code == 422
    assert desk.view() == before
    assert outcome(desk.reply("APPROVE", closingAt=None)) == ACCEPTED, "null means: nothing new"


def test_extension_reaches_an_agent_that_is_working(open_office) -> None:
    """People is in a model call when the user extends the bid with a reply to legal. The old time passes meanwhile."""
    held = HeldCall(SECTIONS["people"])
    model, closes = FakeLlm(before=held), closing(seconds=2)
    desk = open_office(model).begin("people", "legal", closingAt=closes)
    assert held.reached.wait(5)
    desk.wait_for("legal", "WAITING_USER")
    assert outcome(desk.reply("APPROVE", agent="legal", closingAt=closing())) == ACCEPTED
    until_closed(closes)
    held.release.set()
    people = desk.wait("people")
    assert (people["status"], people["error"]) == ("WAITING_USER", None)
    assert model.calls_for(desk.tender, SECTIONS["people"]) == LOOP * 2


def test_earlier_closing_time_stops_an_agent_that_is_working(open_office) -> None:
    """The bid is closed for legal, so nobody may go on paying for people."""
    held = HeldCall(SECTIONS["people"])
    model = FakeLlm(before=held)
    desk = open_office(model).begin("people", "legal")
    assert held.reached.wait(5)
    desk.wait_for("legal", "WAITING_USER")
    assert outcome(desk.close_bid("legal")) == BID_CLOSED
    held.release.set()
    people = desk.wait("people")
    assert (people["status"], people["error"]) == ("FAILED", "BID_CLOSED")
    assert model.calls_for(desk.tender, SECTIONS["people"]) == ["write"]


def test_agent_that_finishes_later_does_not_bring_the_old_time_back(open_office) -> None:
    """People is in its very last call while the bid is extended. Its draft must be open for approval afterwards."""
    held = HeldCall(SECTIONS["people"], number=4)
    closes = closing(seconds=2)
    desk = open_office(FakeLlm(before=held)).begin("people", "legal", closingAt=closes)
    assert held.reached.wait(5)
    desk.wait_for("legal", "WAITING_USER")
    assert outcome(desk.reply("APPROVE", agent="legal", closingAt=closing())) == ACCEPTED
    held.release.set()
    assert desk.wait("people")["status"] == "WAITING_USER"
    until_closed(closes)
    assert outcome(desk.reply("APPROVE", agent="people")) == ACCEPTED
