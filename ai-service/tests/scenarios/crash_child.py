"""Runs in its own process and is killed with SIGKILL: before the n-th save or model call, or when a scene is set.

Prints one line for every event, so the parent knows what the user had been promised before the lights went out.
"""

import json
import os
import signal
import sys
from threading import Event, Lock
from typing import Any

from langgraph.checkpoint.postgres import PostgresSaver

from app.core.db import open_pool
from app.errors import ModelTimeout
from app.repositories.run_repository import PostgresRuns
from app.service.run_service import RunService
from tests.scenarios.models import UNHAPPY, FakeLlm, fix_once
from tests.scenarios.office import ALL, Desk, Office, until


def say(*words: Any) -> None:
    print(*words, flush=True)


def die() -> None:
    os.kill(os.getpid(), signal.SIGKILL)
    Event().wait()  # the signal may need a moment, and nothing may happen in it


class KillSwitch:
    """Counts what the process does. only limits the count to some kinds of events."""

    def __init__(self, die_at: int, only: list[str] | None = None) -> None:
        self._die_at, self._only, self._seen, self._lock = die_at, only, 0, Lock()

    def before(self, event: str) -> None:
        with self._lock:
            if self._only is None or event in self._only:
                self._seen += 1
                if self._seen == self._die_at:
                    die()
            say("event", event)


def watch(target: type, switch: KillSwitch, names: tuple[str, ...]) -> type:
    """The real class, with a chance to die right before each of the named methods."""

    def wrap(name: str) -> Any:
        def method(self: Any, *args: Any, **kwargs: Any) -> Any:
            switch.before(name)
            return getattr(target, name)(self, *args, **kwargs)

        return method

    return type(target.__name__, (target,), {name: wrap(name) for name in names})


def play_story(office: Office, wanted: dict[str, Any], replies: list[list[str]]) -> None:
    """One agent, from the start to the approval."""
    created = office.post(wanted)
    say("started", created.status_code)
    desk = Desk(office, wanted, created.json()["id"])
    for action, text in replies:
        version = desk.wait()["version"]
        say("sent", action)
        response = desk.reply(action, version, text)
        say("accepted" if response.status_code == 202 else "refused", action)
    task = desk.wait()
    say("end", json.dumps({"status": task["status"], "version": task["version"], "draft": task["draft"]}))


def play_mixed_team(office: Office, wanted: dict[str, Any], writing: Event) -> None:
    """Finance waits, technical failed, people is in a paid call, legal is approved. Then the power goes out."""
    desk = Desk(office, wanted, office.post(wanted).json()["id"])
    status = {"finance": "WAITING_USER", "technical": "FAILED", "legal": "WAITING_USER"}
    until(lambda: all(desk.task(agent)["status"] == wish for agent, wish in status.items()), "not ready")
    assert desk.reply("APPROVE", agent="legal").status_code == 202
    until(lambda: desk.task("legal")["status"] == "DONE" and writing.is_set(), "not approved")
    die()


def make_model(options: dict[str, Any], switch: KillSwitch, writing: Event) -> FakeLlm:
    failures = [ModelTimeout("slow")] if options.get("fail_first_review") else []

    def before(kind: str, data: Any) -> None:
        if data.context.tender.code != options["wanted"]["tender"]["code"]:
            return
        switch.before(kind)
        if kind == "review" and failures:
            raise failures.pop()
        if options["scene"] == "mixed" and data.kind == "TECHNICAL":
            raise ModelTimeout("slow")
        if options["scene"] == "mixed" and data.kind == "PERSONNEL":
            writing.set()
            Event().wait()

    return FakeLlm(before=before, review=(lambda _: UNHAPPY) if options.get("never_happy") else fix_once)


def main(options: dict[str, Any]) -> None:
    switch = KillSwitch(options.get("die_at", 0), options.get("only"))
    writing = Event()
    saver_type = watch(PostgresSaver, switch, ("put", "put_writes"))
    runs_type = watch(PostgresRuns, switch, ("save_run", "claim_task", "finish_task"))
    model = make_model(options, switch, writing)
    with open_pool(options["url"], 12) as pool:
        saver = saver_type(pool)
        saver.setup()
        office = Office(RunService("MOCK", {"fast": model, "smart": model}, runs_type(pool), saver))
        if options["scene"] == "story":
            play_story(office, options["wanted"], options["replies"])
            office.service.close()
        elif options["scene"] == "mixed":
            assert options["wanted"]["agents"] == list(ALL)
            play_mixed_team(office, options["wanted"], writing)
        else:
            office.service.continue_unfinished()
            Event().wait(20)


if __name__ == "__main__":
    main(json.loads(sys.argv[1]))
