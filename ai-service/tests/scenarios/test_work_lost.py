"""The saved work of one agent is gone, for example because an older backup was restored."""

from threading import Event

import pytest

from tests.scenarios.models import FakeLlm
from tests.scenarios.office import ACCEPTED, ALL, Desk, outcome

WORK_LOST = (409, "WORK_LOST")


@pytest.fixture
def lost(postgres, open_postgres_office) -> Desk:
    """Four drafts were waiting. The one of people is gone."""
    desk = open_postgres_office(FakeLlm()).start(*ALL)
    postgres[1].delete_thread(f"{desk.run_id}:people")
    return desk


def test_lost_section_is_named_and_the_others_go_on(lost: Desk) -> None:
    people = lost.task("people")
    assert (people["status"], people["error"], people["draft"]) == ("FAILED", "WORK_LOST", None)
    assert people["errorText"]
    assert lost.view()["busy"] is False
    assert outcome(lost.reply("APPROVE", 1, agent="legal")) == ACCEPTED
    assert lost.wait("legal")["status"] == "DONE"
    assert outcome(lost.reply("RETURN", 1, "Shorter", agent="finance")) == ACCEPTED
    assert lost.wait("finance")["version"] == 2


@pytest.mark.parametrize("action", ["APPROVE", "RETURN", "RETRY"])
def test_reply_to_a_lost_section_says_what_happened(lost: Desk, action: str) -> None:
    """The screen shows 'failed', so the first thing the user presses is 'try again'. The answer must be the true reason."""
    assert outcome(lost.reply(action, 1, "Shorter", agent="people")) == WORK_LOST


def test_lost_section_can_be_written_in_a_new_run(lost: Desk) -> None:
    lost.reply("RETRY", 1, agent="people")
    again = lost.office.post(lost.wanted | {"agents": ["people"]})
    assert outcome(again) == ACCEPTED
    assert Desk(lost.office, lost.wanted, again.json()["id"]).wait("people")["status"] == "WAITING_USER"


def test_work_lost_while_it_was_running_does_not_stop_the_restart(postgres, open_postgres_office) -> None:
    """The service stopped in the middle of two drafts, and only one of them was in the backup."""
    writing, release = Event(), Event()

    def hold(*_: object) -> None:
        writing.set()
        release.wait(5)

    first = open_postgres_office(FakeLlm(before=hold))
    desk = first.begin("finance", "people")
    assert writing.wait(5)
    first.service._stopping.set()
    release.set()
    first.service.close()
    postgres[1].delete_thread(f"{desk.run_id}:people")

    later = desk.at(open_postgres_office(FakeLlm()))
    later.office.service.continue_unfinished()
    assert later.wait("finance")["status"] == "WAITING_USER"
    assert (later.task("people")["status"], later.task("people")["error"]) == ("FAILED", "WORK_LOST")
    assert outcome(later.office.post(desk.wanted | {"agents": ["people"]})) == ACCEPTED
