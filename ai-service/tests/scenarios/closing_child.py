"""Like crash_child, for a bid with a closing time: sets one scene, then kills its own process with SIGKILL."""

import json
import sys
from threading import Event
from typing import Any

from langgraph.checkpoint.postgres import PostgresSaver

from app.core.db import open_pool
from app.model.run import TaskStatus
from app.repositories.run_repository import PostgresRuns, TaskRow
from app.service.run_service import RunService
from tests.agents.helpers import closing
from tests.scenarios.crash_child import die, say
from tests.scenarios.models import FakeLlm, HeldCall
from tests.scenarios.office import Desk, Office, outcome, until_closed

REVIEW, REWRITE = 2, 5


class RunsWithoutEnd(PostgresRuns):
    """The approval is saved with the draft, but the power fails before the row says DONE."""

    def finish_task(self, task: TaskRow) -> None:
        if task.status == TaskStatus.DONE:
            Event().wait()
        super().finish_task(task)


def close_while_reviewing(office: Office, wanted: dict[str, Any], held: HeldCall) -> None:
    wanted["closingAt"] = closing(seconds=2)
    say("started", office.post(wanted).status_code)
    assert held.reached.wait(10)
    until_closed(wanted["closingAt"])


def approve_in_time(office: Office, wanted: dict[str, Any], _: HeldCall) -> None:
    desk = Desk(office, wanted, office.post(wanted).json()["id"])
    desk.wait()
    closes = closing(seconds=1)
    say("approved", *outcome(desk.reply("APPROVE", closingAt=closes)))
    until_closed(closes)


def extend(office: Office, wanted: dict[str, Any], held: HeldCall) -> None:
    desk = Desk(office, wanted, office.post(wanted).json()["id"])
    desk.wait()
    say("closed", *outcome(desk.close_bid()))
    say("extended", *outcome(desk.reply("RETURN", text="Shorter", closingAt=closing())))
    assert held.reached.wait(10)


SCENES = {"review": (close_while_reviewing, REVIEW), "approve": (approve_in_time, 0), "extend": (extend, REWRITE)}


def main(options: dict[str, Any]) -> None:
    play, held_call = SCENES[options["scene"]]
    held = HeldCall("CAPABILITY", held_call)
    model = FakeLlm(before=held)
    with open_pool(options["url"], 12) as pool:
        saver = PostgresSaver(pool)
        saver.setup()
        play(Office(RunService("MOCK", {"fast": model, "smart": model}, RunsWithoutEnd(pool), saver)),
             options["wanted"], held)
        die()


if __name__ == "__main__":
    main(json.loads(sys.argv[1]))
