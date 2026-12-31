"""Starts processes that get killed, and reads what they had promised the user."""

import json
import signal
import subprocess
import sys
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from pathlib import Path
from typing import Any
from uuid import UUID

import psycopg

from tests.scenarios.office import Desk, Office, bid

ROOT = Path(__file__).resolve().parents[2]
AT_ONCE = 10


@dataclass(frozen=True)
class Story:
    replies: tuple[tuple[str, str], ...]
    changes: dict[str, Any]
    fail_first_review: bool = False


@dataclass(frozen=True)
class Crash:
    """die_at 0 is the run that nobody interrupts."""

    die_at: int
    wanted: dict[str, Any]
    replies: tuple[tuple[str, str], ...]
    lines: tuple[str, ...]
    killed: bool

    def said(self, start: str) -> list[str]:
        return [line.removeprefix(start).strip() for line in self.lines if line.startswith(start)]

    @property
    def replies_sent(self) -> int:
        """Counted when sent, so a reply whose answer never came back also counts."""
        return len(self.said("sent"))

    @property
    def paid_calls(self) -> int:
        return sum(line in ("event write", "event review") for line in self.lines)

    @property
    def place(self) -> str:
        """Where it died, in words, for the failure message."""
        return f"#{self.die_at} after {self.said('event')[-1:] or 'nothing'}"


def run_child(module: str = "crash_child", **options: Any) -> subprocess.CompletedProcess[str]:
    return subprocess.run(
        [sys.executable, "-m", f"tests.scenarios.{module}", json.dumps(options)],
        cwd=ROOT, capture_output=True, text=True, timeout=40, check=False,
    )


def play(url: str, story: Story, die_at: int = 0) -> Crash:
    wanted = bid(**story.changes)
    child = run_child(
        url=url, scene="story", die_at=die_at, wanted=wanted, replies=story.replies,
        fail_first_review=story.fail_first_review,
    )
    killed = child.returncode == -signal.SIGKILL
    assert killed or child.returncode == 0, child.stderr
    return Crash(die_at, wanted, story.replies, tuple(child.stdout.splitlines()), killed)


def play_every_crash(url: str, story: Story, saves: int) -> list[Crash]:
    """One process for every place where something is saved or paid for."""
    with ThreadPoolExecutor(AT_ONCE) as pool:
        return list(pool.map(lambda die_at: play(url, story, die_at), range(1, saves + 1)))


def find_desk(url: str, office: Office, wanted: dict[str, Any]) -> Desk | None:
    """The run of this bid, or None when the process died before there was one."""
    with psycopg.connect(url) as connection:
        row = connection.execute(
            "select id from ai.agent_run where company_id = %s", [UUID(wanted["companyId"])],
        ).fetchone()
    return Desk(office, wanted, str(row[0])) if row else None
