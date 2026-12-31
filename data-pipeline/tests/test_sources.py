from datetime import datetime, timezone
from pathlib import Path

import httpx
import pytest

from antova_data.config import Settings, load_settings
from antova_data.errors import MissingKeys, SourceError
from antova_data.http import open_client
from antova_data.publish import publish_tenders
from antova_data.sources.apify import fetch_tenders
from antova_data.sources.press import fetch_articles
from antova_data.sources.vnsocial import fetch_posts

RUN = {"id": "r1", "defaultDatasetId": "d1"}
FEED = "https://bao.vn/rss/a.rss"
RSS = """<rss><channel>
<item><title>Tin A</title><link>https://bao.vn/a.html</link><description>&lt;p&gt;Nội dung&lt;/p&gt;</description>
<pubDate>Thu, 31 Dec 2026 14:39:18 +07:00</pubDate></item>
<item><title>Thiếu link</title></item></channel></rss>"""


def client(handler):
    return open_client(transport=httpx.MockTransport(handler))


def settings(**values) -> Settings:
    return Settings(lake=Path("lake"), **values)


def test_apify_waits_for_the_run_and_caps_the_cost() -> None:
    seen: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        if request.method == "POST":
            return httpx.Response(201, json={"data": RUN | {"status": "RUNNING"}})
        if "datasets" in request.url.path:
            return httpx.Response(200, json=[{"referenceNo": "IB1"}])
        return httpx.Response(200, json={"data": RUN | {"status": "SUCCEEDED"}})

    rows = fetch_tenders(settings(apify_token="t"), client(handler), "2026-12-30", sleep=lambda _: None)
    assert rows == [{"referenceNo": "IB1"}]
    assert seen[0].url.params["maxTotalChargeUsd"] == "0.5"
    assert all("t" not in request.url.params.values() for request in seen)


def test_apify_failed_run_is_an_error() -> None:
    with pytest.raises(SourceError, match="FAILED"):
        fetch_tenders(
            settings(apify_token="t"),
            client(lambda _: httpx.Response(201, json={"data": RUN | {"status": "FAILED"}})), "2026-12-30",
        )


def test_sources_without_keys_are_skipped() -> None:
    offline = client(lambda _: pytest.fail("không được gọi ra ngoài"))
    with pytest.raises(MissingKeys):
        fetch_tenders(settings(), offline, "2026-12-30")
    with pytest.raises(MissingKeys):
        fetch_posts(settings(vnsocial_username="u"), offline, datetime.now(timezone.utc))
    with pytest.raises(MissingKeys):
        publish_tenders(settings(backend_url="http://b"), offline, [])


def test_press_reads_rss_and_obeys_robots() -> None:
    rows = fetch_articles((FEED,), client(lambda r: httpx.Response(200, text="" if "robots" in r.url.path else RSS)))
    assert [(row["title"], row["publishedAt"]) for row in rows] == [("Tin A", "2026-12-31T14:39:18+07:00")]
    blocked = client(lambda _: httpx.Response(200, text="User-agent: *\nDisallow: /rss/"))
    with pytest.raises(SourceError, match="robots"):
        fetch_articles((FEED,), blocked)


def test_press_broken_rss_is_an_error() -> None:
    with pytest.raises(SourceError, match="không đọc được"):
        fetch_articles((FEED,), client(lambda r: httpx.Response(200, text="" if "robots" in r.url.path else "<rss>")))


def test_vnsocial_reads_active_topics_without_author_names() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        if request.url.path.endswith("/login"):
            return httpx.Response(200, json={"success": True, "object": {"token": "x"}})
        if request.url.path.endswith("/projects"):
            assert request.url.params["type"] == "TOPIC_POLICY"
            topics = [{"id": "1", "name": "Đấu thầu", "status": True}, {"id": "2", "name": "Tắt", "status": False}]
            return httpx.Response(200, json={"object": {"data": topics}})
        return httpx.Response(200, json={"object": [{"postLink": "https://a", "title": "T", "userName": "Nguyễn Văn A"}]})

    keys = {"vnsocial_username": "u", "vnsocial_password": "p"}
    rows = fetch_posts(settings(**keys), client(handler), datetime.now(timezone.utc))
    assert [(row["topic"], row["url"]) for row in rows] == [("Đấu thầu", "https://a")]
    assert "Nguyễn Văn A" not in str(rows)


def test_vnsocial_refusal_with_status_200_is_an_error() -> None:
    refused = client(lambda _: httpx.Response(200, json={"success": False, "message": "Failed to authenticate token."}))
    keys = {"vnsocial_username": "u", "vnsocial_password": "p"}
    with pytest.raises(SourceError, match="từ chối ở .*/login: Failed to authenticate"):
        fetch_posts(settings(**keys), refused, datetime.now(timezone.utc))


def test_publish_sends_batches_with_the_key() -> None:
    sizes: list[int] = []

    def handler(request: httpx.Request) -> httpx.Response:
        import json
        assert request.headers["X-Import-Key"] == "k"
        sizes.append(len(json.loads(request.content)["tenders"]))
        return httpx.Response(200, json={"data": {"created": sizes[-1], "updated": 0}})

    total = publish_tenders(settings(backend_url="http://b", import_key="k"), client(handler), [{"code": "x"}] * 450)
    assert (sizes, total) == ([200, 200, 50], {"created": 450, "updated": 0})


def test_errors_and_settings_do_not_show_keys() -> None:
    loaded = load_settings({"ANTOVA_APIFY_TOKEN": "bi-mat", "ANTOVA_VNPT_VNSOCIAL_PASSWORD": "bi-mat"})
    assert "bi-mat" not in repr(loaded)
    with pytest.raises(SourceError) as error:
        fetch_tenders(loaded, client(lambda _: httpx.Response(401, text="bi-mat")), "2026-12-30")
    assert "bi-mat" not in str(error.value)
