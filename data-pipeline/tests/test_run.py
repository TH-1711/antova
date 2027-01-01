import json
from datetime import date

import httpx
import pytest

from antova_data.config import Settings
from antova_data.errors import MissingKeys, SourceError
from antova_data.lake import raw_file, read_rows, silver_file
from antova_data.run import WAIT_SECONDS, Steps, daily

DAY = date(2027, 1, 2)
FEED = "https://bao.vn/rss"
RSS = "<rss><channel><item><title>Tin về Bệnh viện A</title><link>https://bao.vn/a</link></item></channel></rss>"
TENDER = {
    "referenceNo": "IB2600000001", "title": "Mua phần mềm", "buyer": "Bệnh viện A",
    "estimatedValue": 900000000, "deadlineAt": "2027-01-06T09:00:00+07:00",
}


class Servers:
    """Thay cho Apify, báo và backend. Nguồn nào nằm trong down thì trả mã 500."""

    def __init__(self, *down: str) -> None:
        self.down = down
        self.calls: list[str] = []
        self.since = ""
        self.sent: list[dict] = []

    def __call__(self, request: httpx.Request) -> httpx.Response:
        host, path = request.url.host, request.url.path
        self.calls.append(f"{host}{path}")
        if host in self.down:
            return httpx.Response(500)
        if host == "bao.vn":
            return httpx.Response(200, text="" if path == "/robots.txt" else RSS)
        if host == "backend":
            self.sent += json.loads(request.content)["tenders"]
            return httpx.Response(200, json={"data": {"created": 1, "updated": 0}})
        if path.endswith("/items"):
            return httpx.Response(200, json=[TENDER])
        self.since = json.loads(request.content)["publishedSince"]
        return httpx.Response(200, json={"data": {"id": "r", "status": "SUCCEEDED", "defaultDatasetId": "d"}})


def run_daily(lake, servers, **keys):
    settings = Settings(
        lake=lake, apify_url="http://apify", press_feeds=(FEED,), backend_url="http://backend",
        **{"apify_token": "t", "import_key": "k"} | keys,
    )
    waits: list[float] = []
    steps = Steps(sleep=waits.append)
    daily(settings, httpx.Client(transport=httpx.MockTransport(servers)), steps, DAY)
    return steps.failed, waits


def test_whole_day_runs_from_source_to_backend(tmp_path) -> None:
    servers = Servers()
    assert run_daily(tmp_path, servers) == ([], [])
    assert servers.since == "2027-01-01"
    assert [row["code"] for row in servers.sent] == ["IB2600000001"]
    links = read_rows(silver_file(tmp_path, "tender_mentions", "2027-01-02"))
    assert [(row["code"], row["matchedBy"]) for row in links] == [("IB2600000001", "INVESTOR")]


def test_paid_source_is_called_once_and_does_not_block_the_press(tmp_path) -> None:
    servers = Servers("apify")
    assert run_daily(tmp_path, servers) == (["lay_goi_thau"], [])
    assert sum(call.startswith("apify") for call in servers.calls) == 1
    assert servers.sent == []
    assert len(read_rows(silver_file(tmp_path, "articles", "2027-01-02"))) == 1


def test_free_steps_are_retried_then_reported(tmp_path) -> None:
    failed, waits = run_daily(tmp_path, Servers("bao.vn", "backend"))
    assert failed == ["day_vao_backend", "lay_bao_dau_thau"]
    assert waits == [WAIT_SECONDS] * 4


def test_source_without_a_key_is_skipped_not_failed(tmp_path) -> None:
    servers = Servers()
    assert run_daily(tmp_path, servers, apify_token="") == ([], [])
    assert not raw_file(tmp_path, "apify", "2027-01-02").exists()
    assert servers.sent == []


@pytest.mark.parametrize(("error", "tries", "failed"), [
    (MissingKeys("thiếu khóa"), 1, []), (SourceError("hỏng"), 3, ["buoc"]), (KeyError("data"), 1, ["buoc"]),
])
def test_only_source_errors_are_retried(error, tries, failed) -> None:
    calls = []

    def action() -> None:
        calls.append(1)
        raise error

    steps = Steps(sleep=lambda _: None)
    assert steps.run("buoc", action) is False
    assert (len(calls), steps.failed) == (tries, failed)
