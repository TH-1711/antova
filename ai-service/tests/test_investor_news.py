"""News for the risk radar: which articles are picked, and that only a proven label reaches the user."""

from collections.abc import Callable
from typing import Any

import httpx
import pytest
from fastapi.testclient import TestClient

from app.clients.press import FEEDS, PressClient, PressError
from app.main import app
from app.news.router import get_press
from tests.conftest import FakeLlm

URL = "/v1/investor-news"
REQUEST = {"investor": "Công ty Điện lực An Giang", "province": "An Giang"}
NAMED = ("Công ty Điện lực An Giang hủy thầu gói cáp", "Gói cáp bị hủy do không có nhà thầu đáp ứng.")
NEARBY = ("An Giang gia hạn đóng thầu gói cầu đường", "Thời điểm đóng thầu lùi thêm 10 ngày.")
FAR = ("Hà Nội khởi công trường học", "Trường có 30 phòng học.")


def item(title: str, summary: str, number: int, link: str | None = None, day: str = "Thu, 31 Dec 2026") -> str:
    url = link or f"https://baodauthau.vn/bai-post{number}.html"
    return (
        f"<item><title><![CDATA[{title}]]></title><link>{url}</link><pubDate>{day} 22:{number:02}:00 +07:00</pubDate>"
        f'<description><![CDATA[<a href="{url}"><img src="x"/></a><p>{summary}</p>]]></description></item>'
    )


def feed(*items: str) -> str:
    return f"<?xml version='1.0' encoding='UTF-8'?><rss><channel>{''.join(items)}</channel></rss>"


def press_of(*replies: httpx.Response) -> PressClient:
    """One reply per feed, in the order of FEEDS."""
    by_url = dict(zip(FEEDS, replies, strict=True))
    return PressClient(httpx.MockTransport(lambda request: by_url[str(request.url)]))


def press_with(*items: str) -> PressClient:
    return press_of(httpx.Response(200, text=feed(*items)), httpx.Response(200, text=feed()))


@pytest.fixture
def use_press(client: TestClient) -> Callable[[PressClient], None]:
    return lambda press: app.dependency_overrides.update({get_press: lambda: press})


def label(page: int, quote: str, name: str = "CANCELLED") -> dict[str, Any]:
    return {"page": page, "label": name, "quote": quote}


def test_mock_mode_returns_marked_samples_without_reading_the_press(client: TestClient, use_press) -> None:
    def refuse(_: httpx.Request) -> httpx.Response:
        raise AssertionError("mock mode must not read the press")

    use_press(PressClient(httpx.MockTransport(refuse)))
    body = client.post(URL, json=REQUEST).json()

    assert set(body) == {"mode", "items", "scanned", "since", "until"}
    assert body["mode"] == "MOCK"
    assert set(body["items"][0]) == {"title", "url", "publishedAt", "mention", "label", "quote"}
    assert all(one["title"].startswith("[Mẫu]") for one in body["items"])


def test_investor_comes_first_and_other_places_are_left_out(client: TestClient, use_press, use_llm) -> None:
    use_press(press_with(item(*FAR, 9), item(*NEARBY, 8), item(*NAMED, 1)))
    llm: FakeLlm = use_llm({"items": [
        label(1, "Gói cáp bị hủy"), label(2, "đóng thầu lùi thêm 10 ngày", "SCHEDULE_CHANGE"),
    ]})

    body = client.post(URL, json=REQUEST).json()

    assert [(one["mention"], one["label"]) for one in body["items"]] == [
        ("INVESTOR", "CANCELLED"), ("PROVINCE", "SCHEDULE_CHANGE"),
    ]
    assert body["items"][0]["url"] == "https://baodauthau.vn/bai-post1.html"
    assert (body["mode"], body["scanned"]) == ("API", 3)
    # The model reads public articles only. The picture and the link are not part of them.
    assert set(llm.data[0]) == {"pages"}
    assert llm.data[0]["pages"][0]["text"] == "\n".join(NAMED)


def test_a_risk_goes_above_everyday_news_of_the_same_place(client: TestClient, use_press, use_llm) -> None:
    award = ("An Giang chọn được nhà thầu xây cầu", "Liên danh ba thành viên trúng gói thầu.")
    use_press(press_with(item(*award, 9), item(*NEARBY, 1)))
    use_llm({"items": [
        label(1, "Liên danh ba thành viên trúng gói thầu", "AWARD"),
        label(2, "đóng thầu lùi thêm 10 ngày", "SCHEDULE_CHANGE"),
    ]})

    body = client.post(URL, json=REQUEST).json()

    assert [one["label"] for one in body["items"]] == ["SCHEDULE_CHANGE", "AWARD"]


@pytest.mark.parametrize("reply", [
    [label(1, "Chủ đầu tư nợ nhà thầu 5 tỷ đồng")],  # not in the article
    [label(7, "Gói cáp bị hủy")],  # no such article
    [],  # no label at all
])
def test_an_unproven_label_is_removed_but_the_article_stays(client: TestClient, use_press, use_llm, reply) -> None:
    use_press(press_with(item(*NAMED, 1)))
    use_llm({"items": reply})

    body = client.post(URL, json=REQUEST).json()

    assert [(one["title"], one["label"], one["quote"]) for one in body["items"]] == [(NAMED[0], None, None)]


@pytest.mark.parametrize(("quote", "proven"), [
    ("EVN vừa hủy gói cáp số 3", True),  # only the brackets around EVN are missing
    ("EVN vừa hủy gói cáp số 8", False),  # another number
    ("hủy gói cáp", False),  # leaves out the "không" right before it
])
def test_a_missing_bracket_is_forgiven_and_nothing_else(
    client: TestClient, use_press, use_llm, quote: str, proven: bool,
) -> None:
    summary = "(EVN) vừa hủy gói cáp số 3." if "EVN" in quote else "Chủ đầu tư không hủy gói cáp."
    use_press(press_with(item("Tin ở An Giang", summary, 1)))
    use_llm({"items": [label(1, quote)]})

    body = client.post(URL, json=REQUEST).json()

    assert body["items"][0]["quote"] == (quote if proven else None)


def test_no_matching_article_never_asks_the_model(client: TestClient, use_press, use_llm) -> None:
    use_press(press_with(item(*FAR, 9)))
    llm: FakeLlm = use_llm({"items": []})

    body = client.post(URL, json={"investor": "Điện lực An"}).json()

    assert (body["items"], body["scanned"], llm.data) == ([], 1, [])
    assert body["since"] == body["until"] == "2026-12-31T22:09:00+07:00"


def test_ho_chi_minh_city_is_found_under_its_short_name(client: TestClient, use_press, use_llm) -> None:
    use_press(press_with(item("TP.HCM hủy thầu gói chiếu sáng", "Gói thầu dừng từ hôm nay.", 1)))
    use_llm({"items": [label(1, "hủy thầu gói chiếu sáng")]})

    body = client.post(URL, json={"investor": "Sở A", "province": "TP. Hồ Chí Minh"}).json()

    assert [one["mention"] for one in body["items"]] == ["PROVINCE"]


def test_press_down_is_an_error_with_a_reason(client: TestClient, use_press, use_llm) -> None:
    use_llm({"items": []})
    use_press(press_of(httpx.Response(503), httpx.Response(200, text="<html>")))

    response = client.post(URL, json=REQUEST)

    assert response.status_code == 502
    assert response.json() == {"detail": "Chưa đọc được tin từ Báo Đấu thầu. Thử lại sau ít phút."}


def test_request_without_investor_is_refused(client: TestClient) -> None:
    assert client.post(URL, json={"province": "An Giang"}).status_code == 422


def test_one_broken_feed_does_not_hide_the_other() -> None:
    press = press_of(httpx.Response(500), httpx.Response(200, text=feed(item(*NAMED, 1))))

    assert [article.title for article in press.latest()] == [NAMED[0]]


def test_items_that_cannot_be_trusted_are_skipped() -> None:
    good = item(*NAMED, 1)
    press = press_with(
        good, good, item(*NEARBY, 2, link="https://example.com/a.html"),
        item(*NEARBY, 3, link="http://baodauthau.vn/a.html"), item(*FAR, 4, day="hôm nay"), item("", "Trống", 5),
    )

    assert [article.title for article in press.latest()] == [NAMED[0]]


def test_a_feed_with_a_document_type_is_refused() -> None:
    text = "<!DOCTYPE rss [<!ENTITY a 'b'>]>" + feed(item(*NAMED, 1)).split("?>", 1)[1]

    with pytest.raises(PressError):
        press_of(httpx.Response(200, text=text), httpx.Response(200, text=text)).latest()
