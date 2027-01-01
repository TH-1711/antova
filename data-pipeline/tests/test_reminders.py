from pathlib import Path

import httpx
import pytest

from antova_data.config import Settings
from antova_data.errors import MissingKeys
from antova_data.reminders import send_reminders


def test_calls_the_backend_with_the_machine_key() -> None:
    seen = []

    def server(request: httpx.Request) -> httpx.Response:
        seen.append((request.method, request.url.path, request.headers["X-Import-Key"]))
        return httpx.Response(200, json={"data": {"created": 2}})

    settings = Settings(lake=Path("lake"), backend_url="http://api", import_key="k")

    assert send_reminders(settings, httpx.Client(transport=httpx.MockTransport(server))) == 2
    assert seen == [("POST", "/api/v1/deadline-reminders/runs", "k")]


def test_without_a_key_nothing_is_sent() -> None:
    with pytest.raises(MissingKeys):
        send_reminders(Settings(lake=Path("lake")), httpx.Client())
