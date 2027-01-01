import pytest

from antova_data.jobs import mentions, tenders
from antova_data.lake import raw_file, read_rows, silver_file, write_rows

DAY = "2026-12-31"


@pytest.fixture
def lake(tmp_path):
    return tmp_path


def save(lake, source, rows):
    write_rows(raw_file(lake, source, DAY), rows)


def tender(**changes):
    return {
        "referenceNo": "IB2600000001", "title": "Mua phần mềm", "buyer": "Bệnh viện A", "category": "HH",
        "estimatedValue": 900000000, "deadlineAt": "2027-01-06T09:00:00+07:00",
        "fetchedAt": "2026-12-31T06:00:00+07:00", "raw": {"locations": [{"provName": "An Giang"}]},
    } | changes


def run_tenders(lake, *rows):
    save(lake, "apify", rows)
    counts = tenders.run(lake, DAY)
    return counts, *(read_rows(silver_file(lake, name, DAY)) for name in ("tenders", "tenders_held"))


def test_tender_has_every_field_the_backend_needs(lake) -> None:
    _, ready, _ = run_tenders(lake, tender())
    assert ready == [{
        "code": "IB2600000001", "name": "Mua phần mềm", "investor": "Bệnh viện A", "category": "Phần mềm",
        "province": "An Giang", "estimatedPrice": 900000000, "closingAt": "2027-01-06T02:00:00Z",
    }]


def test_newest_copy_wins_and_time_without_zone_is_vietnam_time(lake) -> None:
    newer = tender(title="Tên mới", fetchedAt="2026-12-31T07:00:00+07:00", deadlineAt="2027-01-07T09:00:00")
    _, ready, _ = run_tenders(lake, newer, tender(referenceNo=" ib2600000001 "))
    assert [(row["name"], row["closingAt"]) for row in ready] == [("Tên mới", "2027-01-07T02:00:00Z")]


def test_incomplete_tenders_are_held_with_a_reason(lake) -> None:
    counts, ready, held = run_tenders(
        lake, tender(referenceNo="A", estimatedValue=None), tender(referenceNo="B", deadlineAt="không rõ"),
        tender(referenceNo=None), tender(referenceNo=None), tender(referenceNo="C", buyer="  "),
    )
    assert ready == []
    assert sorted(row["problem"] for row in held) == [
        "MISSING_CLOSING", "MISSING_CODE", "MISSING_CODE", "MISSING_INVESTOR", "MISSING_PRICE",
    ]
    assert counts == {"raw": 5, "ready": 0, "held": 5}


def test_long_text_other_kinds_and_unknown_province(lake) -> None:
    _, ready, _ = run_tenders(lake, tender(title="Dài " * 300, category="XL", raw={}))
    assert len(ready[0]["name"]) == 500
    assert (ready[0]["category"], ready[0]["province"]) == ("Xây lắp", "Chưa rõ")


def test_empty_source_gives_empty_result(lake) -> None:
    assert run_tenders(lake) == ({"raw": 0, "ready": 0, "held": 0}, [], [])


def test_articles_are_merged_and_linked_to_tenders(lake) -> None:
    run_tenders(lake, tender())
    press = {"source": "baodauthau", "url": "https://bao.vn/a.html", "title": "Tin về Bệnh viện A", "summary": "<p>x</p>"}
    other = {"source": "baodauthau", "url": "https://bao.vn/b.html", "title": "Gói IB2600000001", "summary": ""}
    social = press | {"source": "vnsocial", "url": "https://bao.vn/a.html?utm=1", "sentiment": "negative"}
    save(lake, "press", [press, other])
    save(lake, "vnsocial", [social])
    assert mentions.run(lake, DAY) == {"articles": 2, "mentions": 2}
    links = read_rows(silver_file(lake, "tender_mentions", DAY))
    assert {(row["url"], row["matchedBy"], row["sentiment"]) for row in links} == {
        ("https://bao.vn/a.html", "INVESTOR", "negative"), ("https://bao.vn/b.html", "CODE", None),
    }


def test_mentions_run_without_tenders(lake) -> None:
    save(lake, "press", [{"source": "baodauthau", "url": "https://bao.vn/a", "title": "Tin"}])
    assert mentions.run(lake, DAY) == {"articles": 1, "mentions": 0}
    assert read_rows(silver_file(lake, "tender_mentions", DAY)) == []


def test_price_as_text_is_read_and_bad_price_is_held(lake) -> None:
    prices = {"A": "900000000", "B": 0, "C": "liên hệ", "D": -5, "E": 10**18}
    _, ready, held = run_tenders(lake, *(tender(referenceNo=code, estimatedValue=price) for code, price in prices.items()))
    assert [(row["code"], row["estimatedPrice"]) for row in ready] == [("A", 900000000)]
    assert {row["code"]: row["problem"] for row in held} == dict.fromkeys("BCDE", "MISSING_PRICE")


@pytest.mark.parametrize(("source", "expected"), [
    ("Hồ Chí Minh", "TP. Hồ Chí Minh"), ("Thành phố Hồ Chí Minh", "TP. Hồ Chí Minh"),
    ("Tỉnh An Giang", "An Giang"), ("Thành phố Đà Nẵng", "Đà Nẵng"),
])
def test_province_is_written_the_way_the_app_filters(lake, source, expected) -> None:
    _, ready, _ = run_tenders(lake, tender(raw={"locations": [{"provName": source}]}))
    assert ready[0]["province"] == expected
