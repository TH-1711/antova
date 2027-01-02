"""The backend says how an old lost bid matches. Each agent then gets the cases about its own requirements."""

from typing import Any

import pytest

from app.agents.lessons import cases_for, for_reviewer, lessons_for
from app.agents.worker import WriteTask
from app.core.labels import Destination
from app.llm.outbound import prepare
from app.model.run import Lesson, MatchedCase
from app.shared import SourcedRequirement
from tests.agents.helpers import RecordingLlm, request, wait_idle

CONTRACT = {"id": "r-contract", "group": "kinh_nghiem", "name": "Hợp đồng tương tự", "page": 22,
            "condition": "Từ 1,2 tỷ", "quote": "Có quy mô tối thiểu 1,2 tỷ đồng"}
REVENUE = {"id": "r-revenue", "group": "tai_chinh", "name": "Doanh thu bình quân", "page": 20,
           "condition": "Từ 2 tỷ", "quote": "Doanh thu bình quân tối thiểu 2 tỷ đồng"}
STAFF = {"id": "r-staff", "group": "nhan_su", "name": "Quản lý dự án", "page": 30,
         "condition": "Từ 5 năm", "quote": "Quản lý dự án có tối thiểu 5 năm kinh nghiệm"}
OWNED = [SourcedRequirement.model_validate(one) for one in (REVENUE, CONTRACT)]
IDS = ["r-revenue", "r-contract"]


def case(name: str, matched_by: str | None = "METRIC", *ids: str, **changes: Any) -> dict[str, Any]:
    return {"id": name, "title": f"Gói {name}", "category": "Phần mềm", "reason": f"Lý do của {name}",
            "lesson": f"Cách né của {name}", "cause": "NOT_PROVEN", "matchedBy": matched_by,
            "requirementIds": list(ids)} | changes


def matched(*cases: dict[str, Any]) -> list[MatchedCase]:
    return [MatchedCase.model_validate(one) for one in cases]


def picked(*cases: dict[str, Any]) -> list[str]:
    return [one.id for one in cases_for(OWNED, IDS, matched(*cases))]


def test_same_metric_comes_first_then_same_group_then_words() -> None:
    assert picked(case("words", "TEXT"), case("group", "GROUP", "r-revenue"), case("metric", "METRIC", "r-contract")) == [
        "metric", "group", "words"]


def test_a_case_about_a_requirement_of_another_department_is_left_out() -> None:
    assert picked(case("staff", "METRIC", "r-staff"), case("mine", "GROUP", "r-contract")) == ["mine"]


def test_surer_cases_push_out_the_ones_only_words_can_compare() -> None:
    many = [case(f"m{number}", "METRIC", "r-contract") for number in range(7)]
    assert picked(case("words", "TEXT"), *many) == ["m0", "m1", "m2"]


def test_many_cases_of_one_requirement_leave_room_for_the_only_case_of_another() -> None:
    many = [case(f"m{number}", "METRIC", "r-contract") for number in range(7)]
    assert picked(*many, case("only", "METRIC", "r-revenue"))[:2] == ["m0", "only"]


def test_cases_writing_cannot_fix_do_not_push_out_the_lesson_of_one_it_can() -> None:
    short = [case(f"s{number}", "METRIC", "r-contract", cause="LACK_CAPACITY") for number in range(5)]
    lessons = lessons_for(IDS, matched(*short, case("fixable", "METRIC", "r-contract")))
    assert [one.avoid for one in lessons] == ["Cách né của fixable"]


def test_a_price_in_a_lesson_is_hidden_on_its_way_to_an_outside_model() -> None:
    lesson = Lesson(requirements=[1], avoid="Giá dự thầu 1.250.000.000 VND quá cao, xem lại chi phí")
    tender = {"code": "x", "name": "x", "investor": "x", "category": "x"}
    task = WriteTask.model_validate({
        "kind": "CAPABILITY", "brief": {"preferences": [], "canAsk": False}, "toolResults": {}, "answers": [],
        "context": {"tender": tender, "requirements": [], "capabilities": []}, "lessons": [lesson]})
    sent = prepare(task, Destination.VNPT)
    assert "1.250.000.000" not in sent and "xem lại chi phí" in sent


def test_a_bid_lost_on_price_never_reaches_an_agent() -> None:
    assert picked(case("price", None, cause="PRICE"), case("listed", "TEXT", cause="PRICE")) == []


def test_a_case_from_an_older_backend_is_still_compared_by_words() -> None:
    old = {key: value for key, value in case("old").items() if key not in ("cause", "matchedBy", "requirementIds")}
    assert picked(old) == ["old"]


@pytest.mark.parametrize(("cause", "told"), [
    ("NOT_PROVEN", True), ("MISSING_DOCUMENT", True), ("LACK_CAPACITY", False), ("UNKNOWN", False), (None, False),
])
def test_the_writer_is_told_only_what_writing_or_asking_can_fix(cause: str | None, told: bool) -> None:
    lessons = lessons_for(IDS, matched(case("c", "METRIC", "r-contract", cause=cause)))
    assert [(one.requirements, one.avoid) for one in lessons] == ([([2], "Cách né của c")] if told else [])


def test_the_reviewer_does_not_get_the_ids_of_the_backend() -> None:
    [sent] = for_reviewer(matched(case("c", "METRIC", "r-contract")))
    assert "requirementIds" not in sent.model_dump(by_alias=True) and sent.matched_by == "METRIC"


@pytest.mark.parametrize(("changes", "sure"), [
    ({}, True),
    ({"hasSource": False}, False),
    ({"matchedBy": "GROUP"}, False),
    ({"cause": "LACK_CAPACITY"}, False),
    ({"cause": "MISSING_DOCUMENT"}, False),
])
def test_only_a_proven_case_of_the_same_metric_that_writing_can_fix_may_block(changes: dict, sure: bool) -> None:
    [one] = matched(case("c", "METRIC", "r-contract", **({"hasSource": True} | changes)))
    assert one.may_block is sure


@pytest.mark.parametrize(("cause", "kind"), [("NOT_PROVEN", "WRITE"), ("MISSING_DOCUMENT", "DOCUMENT")])
def test_a_missing_paper_is_something_to_ask_for_and_not_to_write_about(cause: str, kind: str) -> None:
    [lesson] = lessons_for(IDS, matched(case("c", "METRIC", "r-contract", cause=cause)))
    assert lesson.kind == kind


def test_the_first_draft_is_written_with_the_lesson_and_without_the_old_bid(open_service) -> None:
    model = RecordingLlm()
    service = open_service(model)
    asked = request("finance", "people", requirements=[REVENUE, CONTRACT, STAFF],
                    lossCases=[case("c", "METRIC", "r-contract"), case("s", "METRIC", "r-staff")])
    wait_idle(service, service.start_run(asked).id, asked.company_id)

    first = {data.kind: data for kind, data in reversed(list(zip(model.calls, model.data, strict=True))) if kind == "write"}
    assert [(one.requirements, one.avoid) for one in first["CAPABILITY"].lessons] == [([2], "Cách né của c")]
    assert [(one.requirements, one.avoid) for one in first["PERSONNEL"].lessons] == [([1], "Cách né của s")]
    sent = first["CAPABILITY"].model_dump_json()
    assert "Lý do của c" not in sent and "Gói c" not in sent
