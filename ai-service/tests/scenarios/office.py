"""The bidder's side: everything goes through HTTP, as the backend sends it."""

import time
from collections.abc import Callable
from datetime import UTC, datetime
from typing import Any
from uuid import uuid4

from fastapi import FastAPI
from fastapi.testclient import TestClient
from httpx import Response

from app.router.run_router import router
from app.service.run_service import RunService
from tests.agents.helpers import closing, sample

URL = "/v1/agent-runs"
ALL = ("finance", "technical", "people", "legal")
SECTIONS = {"finance": "CAPABILITY", "technical": "TECHNICAL", "people": "PERSONNEL", "legal": "COVER_LETTER"}
WAIT_SECONDS = 10


def bid(*agents: str, **changes: Any) -> dict[str, Any]:
    """JSON of a start request. New company, bid and tender code each time, so tests can share one database."""
    tender = sample()["tender"] | {"code": f"IB{uuid4().hex[:12]}"}
    ids = {"companyId": str(uuid4()), "bidId": str(uuid4()), "tender": tender, "closingAt": closing()}
    return sample() | ids | {"agents": list(agents or ("finance",))} | changes


def without_facts(*kinds: str) -> list[dict[str, Any]]:
    return [fact for fact in sample()["facts"] if fact["kind"] not in (kinds or ("FINANCE", "CONTRACT"))]


def until(ready: Callable[[], Any], message: str, seconds: float = WAIT_SECONDS) -> Any:
    deadline = time.monotonic() + seconds
    while not (result := ready()):
        assert time.monotonic() < deadline, message
        time.sleep(0.01)
    return result


def until_closed(closing_at: str) -> None:
    until(lambda: datetime.now(UTC) >= datetime.fromisoformat(closing_at), "the bid is still open")


class Office:
    """A running service and the HTTP door to it."""

    def __init__(self, service: RunService) -> None:
        self.service = service
        api = FastAPI()
        api.include_router(router)
        api.state.runs = service
        self.http = TestClient(api, raise_server_exceptions=False)

    def post(self, wanted: dict[str, Any]) -> Response:
        return self.http.post(URL, json=wanted)

    def start(self, *agents: str, **changes: Any) -> "Desk":
        """Start a run and wait until every agent needs the user."""
        desk = self.begin(*agents, **changes)
        desk.wait()
        return desk

    def begin(self, *agents: str, **changes: Any) -> "Desk":
        wanted = bid(*agents, **changes)
        created = self.post(wanted)
        assert created.status_code == 202, created.text
        return Desk(self, wanted, created.json()["id"])


class Desk:
    """One company working on one run."""

    def __init__(self, office: Office, wanted: dict[str, Any], run_id: str) -> None:
        self.office, self.wanted, self.run_id = office, wanted, run_id
        self.company, self.tender = wanted["companyId"], wanted["tender"]["code"]

    def at(self, office: Office) -> "Desk":
        """The same run, seen after the service was started again."""
        return Desk(office, self.wanted, self.run_id)

    def read(self) -> Response:
        return self.office.http.get(f"{URL}/{self.run_id}", params={"companyId": self.company})

    def view(self) -> dict[str, Any]:
        response = self.read()
        assert response.status_code == 200, response.text
        return response.json()

    def task(self, agent: str = "finance") -> dict[str, Any]:
        return next(task for task in self.view()["tasks"] if task["agent"] == agent)

    def wait(self, agent: str = "finance", seconds: float = WAIT_SECONDS) -> dict[str, Any]:
        until(lambda: not self.view()["busy"], "an agent is still busy", seconds)
        return next((task for task in self.view()["tasks"] if task["agent"] == agent), {})

    def wait_for(self, agent: str, status: str) -> None:
        """Like wait, while another agent is still busy."""
        until(lambda: self.task(agent)["status"] == status, f"{agent} is not {status}")

    def reply(self, action: str, version: int = 1, text: str = "", agent: str = "finance", **more: Any) -> Response:
        return self.office.http.post(
            f"{URL}/{self.run_id}/tasks/{agent}/replies",
            params={"companyId": self.company}, json={"action": action, "version": version, "text": text} | more,
        )

    def close_bid(self, agent: str = "finance") -> Response:
        """The backend reports a closing time that has just passed, so no test has to wait for a real one."""
        return self.reply("APPROVE", agent=agent, closingAt=closing(seconds=-1))


def outcome(response: Response) -> tuple[int, str | None]:
    """Status code, and the error code when it was refused."""
    detail = response.json().get("detail") if response.status_code != 500 else None
    return response.status_code, detail["code"] if isinstance(detail, dict) else None


ACCEPTED = (202, None)
