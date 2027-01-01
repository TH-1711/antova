import json
import logging

import pytest

from antova_data.jobs import mentions, tenders
from antova_data.jobs.spark import open_spark
from antova_data.lake import read_json_rows, silver_dir, write_raw

DAY = "2026-12-31"


@pytest.fixture(scope="module")
def spark():
    # Airflow bật log mức INFO, py4j sẽ ghi vào luồng pytest đã đóng.
    logging.getLogger("py4j").setLevel(logging.ERROR)
    session = open_spark("test")
    yield session
    session.stop()


@pytest.fixture
def lake(tmp_path, monkeypatch):
    monkeypatch.setenv("ANTOVA_LAKE_DIR", str(tmp_path))
    return tmp_path


def tender(**changes):
    return {
        "referenceNo": "IB2600000001", "title": "Mua phần mềm", "buyer": "Bệnh viện A", "category": "HH",
        "estimatedValue": 900000000, "deadlineAt": "2027-01-06T09:00:00+07:00",
        "fetchedAt": "2026-12-31T06:00:00+07:00", "raw": {"locations": [{"provName": "An Giang"}]},
    } | changes


def run_tenders(spark, lake, *rows):
    write_raw(lake, "apify", DAY, rows)
    counts = tenders.run(spark, DAY)
    return counts, *(read_json_rows(silver_dir(lake, name, DAY) / "json") for name in ("tenders", "tenders_held"))


def test_tender_has_every_field_the_backend_needs(spark, lake) -> None:
    _, ready, _ = run_tenders(spark, lake, tender())
    assert ready == [{
        "code": "IB2600000001", "name": "Mua phần mềm", "investor": "Bệnh viện A", "category": "Phần mềm",
        "province": "An Giang", "estimatedPrice": 900000000, "closingAt": "2027-01-06T02:00:00Z",
    }]


def test_newest_copy_wins_and_time_without_zone_is_vietnam_time(spark, lake) -> None:
    newer = tender(title="Tên mới", fetchedAt="2026-12-31T07:00:00+07:00", deadlineAt="2027-01-07T09:00:00")
    _, ready, _ = run_tenders(spark, lake, newer, tender(referenceNo=" ib2600000001 "))
    assert [(row["name"], row["closingAt"]) for row in ready] == [("Tên mới", "2027-01-07T02:00:00Z")]


def test_incomplete_tenders_are_held_with_a_reason(spark, lake) -> None:
    counts, ready, held = run_tenders(
        spark, lake, tender(referenceNo="A", estimatedValue=None), tender(referenceNo="B", deadlineAt="không rõ"),
        tender(referenceNo=None), tender(referenceNo=None), tender(referenceNo="C", buyer="  "),
    )
    assert ready == []
    assert sorted(row["problem"] for row in held) == [
        "MISSING_CLOSING", "MISSING_CODE", "MISSING_CODE", "MISSING_INVESTOR", "MISSING_PRICE",
    ]
    assert counts == {"raw": 5, "ready": 0, "held": 5}


def test_long_text_other_kinds_and_unknown_province(spark, lake) -> None:
    _, ready, _ = run_tenders(spark, lake, tender(title="Dài " * 300, category="XL", raw={}))
    assert len(ready[0]["name"]) == 500
    assert (ready[0]["category"], ready[0]["province"]) == ("Xây lắp", "Chưa rõ")


def test_empty_source_gives_empty_result(spark, lake) -> None:
    assert run_tenders(spark, lake) == ({"raw": 0, "ready": 0, "held": 0}, [], [])


def test_articles_are_merged_and_linked_to_tenders(spark, lake) -> None:
    run_tenders(spark, lake, tender())
    press = {"source": "baodauthau", "url": "https://bao.vn/a.html", "title": "Tin về Bệnh viện A", "summary": "<p>x</p>"}
    other = {"source": "baodauthau", "url": "https://bao.vn/b.html", "title": "Gói IB2600000001", "summary": ""}
    social = press | {"source": "vnsocial", "url": "https://bao.vn/a.html?utm=1", "sentiment": "negative"}
    write_raw(lake, "press", DAY, [press, other])
    write_raw(lake, "vnsocial", DAY, [social])
    assert mentions.run(spark, DAY) == {"articles": 2, "mentions": 2}
    links = read_json_rows(silver_dir(lake, "tender_mentions", DAY) / "json")
    assert {(row["url"], row["matchedBy"], row["sentiment"]) for row in links} == {
        ("https://bao.vn/a.html", "INVESTOR", "negative"), ("https://bao.vn/b.html", "CODE", None),
    }


def test_mentions_run_without_tenders(spark, lake) -> None:
    write_raw(lake, "press", DAY, [{"source": "baodauthau", "url": "https://bao.vn/a", "title": "Tin"}])
    assert mentions.run(spark, DAY) == {"articles": 1, "mentions": 0}
    assert json.dumps(read_json_rows(silver_dir(lake, "tender_mentions", DAY) / "json")) == "[]"
