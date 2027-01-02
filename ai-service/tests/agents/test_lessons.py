"""The reviewer of a draft knows the bids that were lost before. The writer does not."""

from typing import Any
from uuid import uuid4

import pytest
from langgraph.checkpoint.memory import InMemorySaver
from langgraph.graph import START

from app.agents.sdk import check_work, make_team, read_task, run_task
from app.agents.teams.bid_team import AGENTS
from app.agents.worker import to_json
from app.model.run import RunView, UserReply
from app.reviews.schemas import CaseReviewTask, ReviewTask
from tests.agents.helpers import RecordingLlm, request, wait_idle, work

CONTRACT = {"id": "c-contract", "title": "Trượt gói bản quyền", "category": "Phần mềm",
            "reason": "Hợp đồng tương tự không đủ quy mô.", "lesson": "Đối chiếu hợp đồng trước khi nộp.",
            # The backend sends this too, and it is not used here.
            "shared": False}
REQUIREMENT = {"id": "r1", "group": "kinh_nghiem", "name": "Hợp đồng tương tự", "page": 22,
               "condition": "Từ 1,2 tỷ", "quote": "Có quy mô tối thiểu 1,2 tỷ đồng"}
STAFF = {"id": "c-staff", "title": "Trượt gói triển khai", "category": "Phần mềm",
         "reason": "Quản lý dự án không đủ năm kinh nghiệm.", "lesson": "Kiểm hồ sơ nhân sự."}


def filler(number: int) -> dict[str, Any]:
    return {"id": f"c-{number}", "title": "Khác", "category": "Khác", "reason": "xyz", "lesson": "xyz"}


class CitingLlm(RecordingLlm):
    """Finds nothing wrong with the draft itself, and says the same about the old cases every time."""

    def __init__(self, *issues: dict[str, Any]) -> None:
        super().__init__()
        self.issues = list(issues)

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        answer = super().ask(instructions, data, output)
        if isinstance(data, ReviewTask):
            return output.model_validate({"issues": []})
        return output.model_validate({"issues": self.issues}) if isinstance(data, CaseReviewTask) else answer


def finding(level: str = "SUGGESTION", case: str | None = "c-contract", text: str = "Nêu rõ hợp đồng") -> dict[str, Any]:
    return {"level": level, "text": text, "page": 22, "lossCaseId": case}


def run(open_service: Any, model: RecordingLlm, *agents: str, **changes: Any) -> tuple[Any, RunView]:
    """company goes in through changes when the test replies to the run afterwards."""
    service, asked = open_service(model), request(*agents, **changes)
    return service, wait_idle(service, service.start_run(asked).id, asked.company_id)


def asked_as(model: RecordingLlm, kind: str) -> list[Any]:
    return [data for call, data in zip(model.calls, model.data, strict=True) if call == kind]


def test_the_cases_are_a_question_of_their_own_and_the_writer_never_sees_them(open_service) -> None:
    """Asked together, a real model missed plain faults of the draft as soon as the old cases came along."""
    model = CitingLlm()
    run(open_service, model, "finance", lossCases=[CONTRACT])

    assert model.calls == ["write", "review", "cases"]
    assert [case.id for case in asked_as(model, "cases")[0].loss_cases] == ["c-contract"]
    assert asked_as(model, "review")[0].loss_cases == []
    assert CONTRACT["reason"] not in asked_as(model, "write")[0].model_dump_json()


def test_without_cases_nothing_more_is_asked(open_service) -> None:
    model = CitingLlm()
    run(open_service, model, "finance")
    assert model.calls == ["write", "review"]


def test_a_note_about_a_case_reaches_the_user_with_the_case(open_service) -> None:
    _, view = run(open_service, CitingLlm(finding()), "finance", lossCases=[CONTRACT])

    [problem] = [one for one in view.tasks[0].problems if one.code == "REVIEWER_NOTE"]
    assert problem.loss_case.model_dump() == {key: CONTRACT[key] for key in ("id", "title", "reason", "lesson")}


def test_a_case_without_a_document_never_forces_a_rewrite(open_service) -> None:
    model = CitingLlm(finding("BLOCKER"))
    _, view = run(open_service, model, "finance", lossCases=[CONTRACT])

    assert model.calls.count("write") == 1
    assert [one.level for one in view.tasks[0].problems if one.loss_case] == ["SUGGESTION"]


def test_a_sure_case_makes_the_agent_fix_its_draft_once_and_then_only_hints(open_service) -> None:
    """The reviewer never changes its mind here. The user is still not stopped by it."""
    model = CitingLlm(finding())
    _, view = run(open_service, model, "finance", lossCases=[CONTRACT | {"hasSource": True}])

    assert model.calls.count("write") == 2
    assert [one.level for one in view.tasks[0].problems if one.loss_case] == ["SUGGESTION"]


@pytest.mark.parametrize("words", ["Hợp đồng chỉ có 700 triệu", "Giống ca Trượt gói bản quyền"])
def test_a_note_with_a_figure_or_the_name_of_the_old_bid_is_reworded(open_service, words: str) -> None:
    _, view = run(open_service, CitingLlm(finding(text=words)), "finance", lossCases=[CONTRACT])
    [note] = [one for one in view.tasks[0].problems if one.loss_case]
    assert note.text == "Bản nháp chưa làm theo cách né của ca này."


def test_only_one_note_for_each_case_that_was_sent_is_kept(open_service) -> None:
    model = CitingLlm(finding(case="c-invented"), finding(case=None, text="Viết rõ hơn"), finding(), finding(text="Lặp lại"))
    _, view = run(open_service, model, "finance", lossCases=[CONTRACT])

    notes = [one for one in view.tasks[0].problems if one.code == "REVIEWER_NOTE"]
    assert [(one.detail, one.loss_case.id) for one in notes] == [("Nêu rõ hợp đồng", "c-contract")]


def test_from_many_cases_each_agent_gets_the_few_closest_to_its_requirements(open_service) -> None:
    model = CitingLlm()
    many = [*map(filler, range(20)), CONTRACT, STAFF]
    run(open_service, model, "finance", "people", lossCases=many)

    sent = {data.kind: [case.id for case in data.loss_cases] for data in asked_as(model, "cases")}
    assert all(len(ids) == 3 for ids in sent.values())
    assert "c-contract" in sent["CAPABILITY"] and "c-staff" in sent["PERSONNEL"]


@pytest.mark.parametrize(("cause", "told"), [
    ("NOT_PROVEN", ["Trang 22: bản nháp chưa làm theo cách né lỗi cũ: Đối chiếu hợp đồng trước khi nộp."]),
    ("LACK_CAPACITY", []),
])
def test_a_rewrite_gets_the_lesson_and_never_the_words_about_the_old_bid(open_service, cause: str, told: list[str]) -> None:
    model, company = CitingLlm(finding(text="Giống Trượt gói bản quyền, chỉ có 700 triệu")), uuid4()
    cases = [CONTRACT | {"cause": cause, "matchedBy": "METRIC", "requirementIds": ["r1"]}]
    service, view = run(open_service, model, "finance", lossCases=cases, companyId=str(company),
                        requirements=[REQUIREMENT])

    service.reply(view.id, company, "finance", UserReply(action="RETURN", version=1, text="Sửa theo góp ý"))
    wait_idle(service, view.id, company)

    rewrite = asked_as(model, "write")[-1]
    assert [issue.text for issue in rewrite.brief.previous.issues if "cách né" in issue.text] == told
    assert not [word for word in ("Trượt gói", "700 triệu", CONTRACT["reason"]) if word in rewrite.model_dump_json()]
    assert asked_as(model, "cases")[-1].loss_cases


def test_the_sample_run_shows_a_hint_from_a_case_and_none_without_cases(open_service) -> None:
    _, with_case = run(open_service, RecordingLlm(), "finance", lossCases=[CONTRACT])
    _, without = run(open_service, RecordingLlm(), "finance")

    [hint] = [one for one in with_case.tasks[0].problems if one.loss_case]
    assert hint.level == "SUGGESTION" and hint.text.startswith("[Mẫu]") and CONTRACT["title"] not in hint.text
    assert not [one for one in without.tasks[0].problems if one.code == "REVIEWER_NOTE"]


def test_work_saved_before_cases_existed_still_opens_and_goes_on() -> None:
    model = RecordingLlm()

    def ask(level: Any, instructions: str, data: Any, output: Any) -> Any:
        return model.ask(instructions, data, output)

    team = make_team(AGENTS, ask, InMemorySaver(), lambda *_: [], lambda *_: [])
    old = check_work(team, "finance", work()).model_dump(exclude={"loss_cases", "lessons"})
    team.worker.update_state({"configurable": {"thread_id": "t"}}, to_json(old), as_node=START)

    assert run_task(team, "t").status == read_task(team, "t").status == "WAITING_USER"
