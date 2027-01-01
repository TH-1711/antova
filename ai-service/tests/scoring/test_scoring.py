"""From the model's readings to Đạt, Không đạt, Chưa rõ. The model is replaced, everything else is real."""

from typing import Any

import pytest

from app.model.score import CheckedReading, CheckResult, Condition, Conclusion, FilePage, Reading, Reason
from app.service.company_reading import read_company
from app.service.scoring import score
from tests.conftest import FakeLlm
from tests.scoring.helpers import GUARANTEE, days, page, reading, words_only


def check(condition: Condition, pages: list[FilePage], *readings: dict[str, Any]) -> CheckResult:
    found = read_company([condition], pages, FakeLlm({"readings": list(readings)}))
    return score([condition], found).results[0]


def value_of(content: str, value: float, condition: Condition) -> CheckResult:
    return check(condition, [page(content)], reading(content, value))


def test_guarantee_too_short_fails_and_rejects_the_dossier() -> None:
    found = read_company([days()], [page(GUARANTEE)],
                         FakeLlm({"readings": [reading("Hiệu lực: 100 ngày kể từ ngày đóng thầu", 100)]}))
    result = score([days()], found)
    assert result.conclusion == Conclusion.NOT_READY
    [row] = result.results
    assert (row.status, row.severity, row.company_value) == ("khong_dat", "gay_loai", "100 ngày")
    assert row.reason == "Hồ sơ ghi 100 ngày, yêu cầu >= 120 ngày."


@pytest.mark.parametrize(("content", "value", "status"), [
    ("Hiệu lực của bảo lãnh: 120 ngày", 120, "dat"),
    ("Hiệu lực của bảo lãnh: 119 ngày", 119, "khong_dat"),
    ("Hiệu lực của bảo lãnh: 120 (một trăm hai mươi) ngày", 120, "dat"),
    ("Hiệu lực của bảo lãnh: một trăm hai mươi (120) ngày", 120, "dat"),
    ("Hiệu lực của bảo lãnh: 120 ngày kể từ ngày đóng thầu", 120, "dat"),
    ("Hiệu lực của bảo lãnh: 120 ngày kể từ ngày phát hành", 120, "chua_ro"),
    ("Hiệu lực của bảo lãnh: 100 ngày kể từ ngày phát hành", 100, "khong_dat"),
    ("Hiệu lực của bảo lãnh: 5 tháng", 5, "dat"),        # at least 140 days
    ("Hiệu lực của bảo lãnh: 3 tháng", 3, "khong_dat"),  # at most 93 days
    ("Hiệu lực của bảo lãnh: 4 tháng", 4, "chua_ro"),    # 112 to 124 days
    ("Hiệu lực của bảo lãnh: 120 giờ", 120, "chua_ro"),
])
def test_durations(content: str, value: float, status: str) -> None:
    assert value_of(content, value, days()).status == status


@pytest.mark.parametrize(("content", "value", "status"), [
    ("Doanh thu bình quân: 1,9 tỷ đồng", 1_900_000_000, "dat"),
    ("Doanh thu bình quân: 1900 triệu đồng", 1900, "dat"),
    ("Doanh thu bình quân: 1.899.999.999 đồng", 1_899_999_999, "khong_dat"),
    ("Doanh thu bình quân: 1.900.000.000 USD", 1_900_000_000, "chua_ro"),
])
def test_money(content: str, value: float, status: str) -> None:
    assert value_of(content, value, days(value=1_900_000_000, unit="VND")).status == status


def test_start_day_is_found_even_when_the_quote_stops_before_it() -> None:
    row = check(days(), [page("Bảo lãnh có hiệu lực 120 ngày kể từ ngày phát hành thư này.")],
                reading("Bảo lãnh có hiệu lực 120 ngày", 120))
    assert (row.status, row.reason_code) == ("chua_ro", Reason.OTHER_START)


def test_same_start_day_as_the_tender_is_accepted() -> None:
    content = "Bảo hành 24 tháng kể từ ngày nghiệm thu bàn giao."
    warranty = days(value=12, unit="thang", quote="Bảo hành tối thiểu 12 tháng kể từ ngày nghiệm thu bàn giao")
    assert check(warranty, [page(content)], reading("Bảo hành 24 tháng", 24)).status == "dat"


def test_missing_evidence_is_unclear_not_failed() -> None:
    row = check(days(), [page(GUARANTEE)])
    assert (row.status, row.severity, row.reason_code) == ("chua_ro", "can_doc_lai", Reason.NO_EVIDENCE)


@pytest.mark.parametrize("wrong", [
    reading("Hiệu lực: 150 ngày kể từ ngày đóng thầu", 150),
    reading("Hiệu lực: 100 ngày kể từ ngày đóng thầu", 150),
    reading("Hiệu lực: 100 ngày kể từ ngày đóng thầu", 100, page=2),
    reading("Hiệu lực: 100 ngày kể từ ngày đóng thầu", 100, file="khac.txt"),
    reading("Hiệu lực: 100 ngày kể từ ngày đóng thầu", None),
    reading("lực: 100 ngày", 0),
])
def test_invented_answers_never_decide(wrong: dict[str, Any]) -> None:
    row = check(days(), [page(GUARANTEE)], wrong)
    assert (row.status, row.reason_code) == ("chua_ro", Reason.NOT_PROVEN)


def test_old_and_new_guarantee_together_are_unclear() -> None:
    old, new = "Hiệu lực của bảo lãnh: 100 ngày", "Hiệu lực của bảo lãnh: 120 ngày"
    row = check(days(), [page(old), page(new, "moi.txt")], reading(old, 100), reading(new, 120, file="moi.txt"))
    assert (row.status, row.reason_code) == ("chua_ro", Reason.FILES_DISAGREE)
    assert "100 ngày; 120 ngày" in row.reason


def test_words_are_judged_by_the_model_so_a_person_confirms() -> None:
    content = "Bảng tuyên bố đáp ứng kỹ thuật. Chưa kèm bảng tiến độ cung cấp hàng hóa."
    row = check(words_only(), [page(content)],
                reading("Chưa kèm bảng tiến độ cung cấp hàng hóa", None, conditionId="R06", finding="FAILS"))
    assert (row.status, row.confirm) == ("khong_dat", True)
    dropped = check(words_only(), [page(content)],
                    reading("kèm bảng tiến độ cung cấp hàng hóa", None, conditionId="R06", finding="MEETS"))
    assert dropped.status == "chua_ro"


def test_a_scan_is_scored_but_a_person_confirms() -> None:
    content = "Hiệu lực của bảo lãnh: 120 ngày"
    row = check(days(), [page(content, scanned=True)], reading(content, 120))
    assert (row.status, row.confirm) == ("dat", True)


def test_doubtful_requirement_is_not_scored_and_not_asked() -> None:
    llm = FakeLlm({"readings": []})
    condition = days(problem=Reason.REQUIREMENT_DOUBTFUL)
    assert read_company([condition], [page(GUARANTEE)], llm) == {}
    assert llm.data == []
    assert score([condition], {}).results[0].status == "chua_ro"


def test_no_requirement_is_not_ready() -> None:
    assert score([], {}).conclusion == Conclusion.INCOMPLETE


def test_a_number_given_for_a_requirement_without_one_is_not_two_files_that_disagree() -> None:
    content = "Tiến độ cung cấp hàng hóa: 30 ngày, có bản scan kèm theo"
    row = check(words_only(), [page(content)], reading(content, 30, conditionId="R06"))
    assert (row.status, row.reason_code) == ("chua_ro", Reason.NOT_PROVEN)
    assert "khác nhau" not in row.reason


def test_readings_without_a_number_never_pass_a_measured_requirement() -> None:
    usable = CheckedReading(reading=Reading.model_validate(reading("Hiệu lực của bảo lãnh: 120 ngày", None)))
    [row] = score([days()], {"R02": [usable]}).results
    assert (row.status, row.reason_code) == ("chua_ro", Reason.NOT_PROVEN)
