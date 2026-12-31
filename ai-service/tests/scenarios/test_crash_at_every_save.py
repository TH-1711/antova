"""Power cut at every single place where the service saves something or pays for a model call.

Each crash is a real process killed with SIGKILL. One new service then picks all of them up, as after a restart,
and the user finishes the work. The result must be the same as if nothing had happened.
"""

import json
from collections.abc import Iterator
from dataclasses import dataclass
from typing import Any

import pytest
from langgraph.checkpoint.postgres import PostgresSaver

from app.core.db import open_pool
from app.repositories.run_repository import PostgresRuns
from app.service.run_service import RunService
from tests.scenarios.crash_lab import Crash, Story, find_desk, play, play_every_crash
from tests.scenarios.models import FakeLlm
from tests.scenarios.office import Desk, Office, without_facts

STORIES = {
    "return": Story((("RETURN", "Put contract A first"), ("APPROVE", "")), {}),
    "answer": Story((("ANSWER", "Audited reports are ready"), ("APPROVE", "")), {"facts": without_facts()}),
    "retry": Story((("RETRY", ""), ("APPROVE", "")), {}, fail_first_review=True),
}
MAX_REPLIES = 6


@dataclass(frozen=True)
class Recovery:
    """found is what the user saw first after the restart, None when there was no run."""

    crash: Crash
    found: dict[str, Any] | None
    end: dict[str, Any] | None
    calls: list[str]


@dataclass(frozen=True)
class Sweep:
    calm: Crash
    recoveries: list[Recovery]

    def calm_end(self) -> dict[str, Any]:
        """How the story ends without a crash. Must be an approval, or the crashes prove nothing."""
        end = json.loads(self.calm.said("end")[0])
        assert end["status"] == "DONE", f"even without a crash the service refused {self.calm.said('refused')}"
        return end

    def runs(self) -> list[Recovery]:
        self.calm_end()
        found = [item for item in self.recoveries if item.found]
        assert len(found) > 10
        return found


@pytest.fixture(scope="module", params=STORIES)
def sweep(request: pytest.FixtureRequest, database: str) -> Iterator[Sweep]:
    story = STORIES[request.param]
    calm = play(database, story)
    if calm.said("refused"):
        yield Sweep(calm, [])
        return
    crashes = play_every_crash(database, story, len(calm.said("event")))
    model = FakeLlm()
    with open_pool(database, 12) as pool:
        service = RunService("MOCK", {"fast": model, "smart": model}, PostgresRuns(pool), PostgresSaver(pool))
        try:
            service.continue_unfinished()
            yield Sweep(calm, [recover(database, Office(service), model, story, crash) for crash in crashes])
        finally:
            service.close()


def recover(url: str, office: Office, model: FakeLlm, story: Story, crash: Crash) -> Recovery:
    assert crash.killed, f"{crash.place} was not killed"
    desk = find_desk(url, office, crash.wanted)
    if desk is None:
        return Recovery(crash, None, None, model.calls_for(crash.wanted["tender"]["code"]))
    found = desk.wait()
    return Recovery(crash, found, finish(desk, story, found), model.calls_for(desk.tender))


def finish(desk: Desk, story: Story, task: dict[str, Any]) -> dict[str, Any]:
    """The user looks at the screen and does what is still missing from the story."""
    first, words = story.replies[0]
    for _ in range(MAX_REPLIES):
        if task["status"] == "DONE":
            break
        if task["status"] == "FAILED":
            sent = desk.reply("RETRY", task["version"])
        elif task["version"] == 1 and first != "RETRY":
            sent = desk.reply(first, 1, words)
        else:
            sent = desk.reply("APPROVE", task["version"])
        assert sent.status_code == 202, sent.text
        task = desk.wait()
    return task


def test_every_task_can_still_be_brought_to_the_end(sweep: Sweep) -> None:
    assert {item.crash.place: item.end["status"] for item in sweep.runs() if item.end["status"] != "DONE"} == {}


def test_a_crash_never_approves_a_draft(sweep: Sweep) -> None:
    """Only the user approves. A section that is DONE by itself goes into the bid without anyone reading it."""
    approved = [
        f"{item.crash.place}: version {item.found['version']}, draft {item.found['draft']!r}" for item in sweep.runs()
        if item.found["status"] == "DONE" and item.crash.replies_sent < len(item.crash.replies)
    ]
    assert not approved, "\n".join(["DONE without an approval:", *approved])


def test_confirmed_work_is_never_lost(sweep: Sweep) -> None:
    """Once the user got a 202, a crash may cost time, but not the run and not the reply."""
    lost = []
    for item in sweep.recoveries:
        accepted = item.crash.said("accepted")
        if item.crash.said("started") and item.found is None:
            lost.append(f"{item.crash.place}: the run")
        if {"RETURN", "ANSWER"} & set(accepted) and item.found["version"] != 2:
            lost.append(f"{item.crash.place}: the reply")
        if "APPROVE" in accepted and item.found["status"] != "DONE":
            lost.append(f"{item.crash.place}: the approval")
    assert sweep.runs() and lost == []


def test_final_draft_is_the_same_as_without_a_crash(sweep: Sweep) -> None:
    wanted = (sweep.calm_end()["version"], sweep.calm_end()["draft"])
    ends = {item.crash.place: (item.end["version"], item.end["draft"]) for item in sweep.runs()}
    different = [f"{place}: {end}" for place, end in ends.items() if end != wanted]
    assert not different, "\n".join([f"without a crash: {wanted}", *different])


def test_a_crash_costs_at_most_the_call_in_flight(sweep: Sweep) -> None:
    allowed = sweep.calm.paid_calls + 1
    spent = {item.crash.place: item.crash.paid_calls + len(item.calls) for item in sweep.runs()}
    assert {place: calls for place, calls in spent.items() if calls > allowed} == {}


def test_a_crash_never_skips_a_step(sweep: Sweep) -> None:
    """A draft that was not reviewed must not look like one that was. The retry story has one call that only failed."""
    needed = sweep.calm.paid_calls - (1 if any("RETRY" in reply for reply in sweep.calm.replies) else 0)
    spent = {item.crash.place: item.crash.paid_calls + len(item.calls) for item in sweep.runs()}
    assert {place: calls for place, calls in spent.items() if calls < needed} == {}


def test_nothing_is_spent_when_the_start_was_not_saved(sweep: Sweep) -> None:
    """The user saw an error and will press the button again."""
    sweep.calm_end()
    unsaved = [item for item in sweep.recoveries if item.found is None]
    assert unsaved
    assert [item.crash.paid_calls + len(item.calls) for item in unsaved] == [0] * len(unsaved)
