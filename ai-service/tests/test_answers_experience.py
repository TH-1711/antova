"""Two things the clause search does beyond one question and one answer: asking again, and old lost bids."""

from datetime import UTC, date, datetime
from typing import Any

import pytest
from fastapi.testclient import TestClient

import time

from app.answers import by_clause
from app.answers.instructions import CASE_NOTE
from app.embedding.deps import uses_clause_search
from app.embedding.experience import asks_for_experience, pick_cases
from app.llm.deps import get_llm
from app.main import app
from app.shared import LossCase
from tests.tender_text import tender_pages

FILLER = "Quy định chung về điều kiện nghiệm thu hàng hóa sau khi giao tại kho của bên mua. " * 16
INSTRUCTION = {"page": 18, "quote": "được quy định cụ thể tại E-BDL"}
ROW = {"page": 40, "quote": "Giá trị bảo đảm dự thầu: [Hệ thống trích xuất từ E-TBMT]"}
CASES = [
    {"id": "l1", "title": "Trượt vì bảo lãnh hết hạn sớm", "category": "Phần mềm",
     "reason": "Thư bảo lãnh dự thầu có hiệu lực 60 ngày, HSMT yêu cầu 90 ngày.", "lesson": "Soát hiệu lực bảo lãnh."},
    {"id": "l2", "title": "Trượt vì thiếu hợp đồng tương tự", "category": "Xây lắp",
     "reason": "Hợp đồng tương tự không đủ quy mô.", "lesson": "Kiểm quy mô trước khi nộp.", "shared": True},
]


class Replies:
    """Answers in the order given, the last one again when asked more often. Remembers what it was sent."""

    def __init__(self, *replies: dict[str, Any]) -> None:
        self.replies = list(replies)
        self.instructions: list[str] = []
        self.data: list[dict[str, Any]] = []

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        self.instructions.append(instructions)
        self.data.append(data.model_dump(mode="json", by_alias=True))
        reply = self.replies[min(len(self.data), len(self.replies)) - 1]
        time.sleep(reply.get("seconds", 0))
        return output.model_validate({key: value for key, value in reply.items() if key != "seconds"})


@pytest.fixture
def ask(client: TestClient, context: dict):
    """Posts a question about the long sample tender with the clause search on, to a model that gives these replies."""
    app.dependency_overrides[uses_clause_search] = lambda: True

    def post(question: str, *replies: dict[str, Any], **more: Any) -> tuple[Any, Replies]:
        llm = Replies(*replies)
        app.dependency_overrides[get_llm] = lambda: llm
        pages = [page.model_dump() for page in tender_pages()]
        pages += [{"page": number, "text": FILLER} for number in range(60, 85)]
        body = {"question": question, "context": context, "pages": pages} | more
        return client.post("/v1/answers", json=body), llm

    return post


def test_an_answer_that_passes_over_the_data_sheet_row_is_asked_once_more(ask) -> None:
    general = {"found": True, "answer": "Giá trị được quy định tại E-BDL.", "citations": [INSTRUCTION]}
    specific = {"found": True, "answer": "Giá trị lấy từ E-TBMT.", "citations": [INSTRUCTION, ROW]}

    response, llm = ask("Giá trị bảo đảm dự thầu là bao nhiêu?", general, specific)

    body = response.json()
    assert body["answer"] == "Giá trị lấy từ E-TBMT."
    assert body["explanation"]["flags"] == ["VALUE_LEFT_BLANK", "ASKED_AGAIN"]
    assert len(llm.instructions) == 2
    assert "dòng E-CDNT 18.2 cho Mục 18.2" in llm.instructions[1]
    assert llm.data[0] == llm.data[1]


@pytest.mark.parametrize("second", [
    {"found": True, "answer": "Vẫn theo E-BDL.", "citations": [INSTRUCTION]},
    {"found": True, "answer": "Là 30 triệu đồng.", "citations": [{"page": 40, "quote": "là 30 triệu đồng"}]},
    {"found": False, "answer": "Chưa tìm thấy.", "citations": []},
])
def test_a_second_answer_that_is_no_better_is_dropped_and_the_flag_stays(ask, second: dict) -> None:
    general = {"found": True, "answer": "Giá trị được quy định tại E-BDL.", "citations": [INSTRUCTION]}

    response, llm = ask("Giá trị bảo đảm dự thầu là bao nhiêu?", general, second)

    body = response.json()
    assert (response.status_code, body["answer"]) == (200, "Giá trị được quy định tại E-BDL.")
    assert body["explanation"]["flags"] == ["PAIRED_ROW_NOT_CITED"]
    assert len(llm.instructions) == 2


def test_an_answer_that_quotes_the_row_is_not_asked_again(ask) -> None:
    response, llm = ask("Giá trị bảo đảm dự thầu?", {"found": True, "answer": "Lấy từ E-TBMT.", "citations": [ROW]})

    assert response.json()["explanation"]["flags"] == ["VALUE_LEFT_BLANK"]
    assert len(llm.instructions) == 1


def test_a_question_about_experience_gets_the_old_cases_and_says_which_one_it_used(ask) -> None:
    reply = {"found": True, "answer": "Công ty từng trượt vì bảo lãnh chỉ có hiệu lực 60 ngày.", "citations": [],
             "caseIds": ["l1"]}

    response, llm = ask("Công ty từng trượt vì gì ở phần bảo lãnh dự thầu?", reply, lossCases=CASES)

    body = response.json()
    # The backend accepts an answer without a quote of the tender only when it names the cases it rests on.
    assert response.status_code == 200 and body["citations"] == [] and body["caseIds"] == ["l1"]
    assert llm.instructions[0].endswith(CASE_NOTE)
    assert [case["id"] for case in llm.data[0]["lossCases"]] == ["l1", "l2"]
    assert body["explanation"]["experience"] == {
        "casesSearched": 2,
        "cases": [
            {"id": "l1", "title": "Trượt vì bảo lãnh hết hạn sớm", "category": "Phần mềm", "sameCategory": True,
             "foundBy": "ALL", "used": True},
            {"id": "l2", "title": "Trượt vì thiếu hợp đồng tương tự", "category": "Xây lắp", "sameCategory": False,
             "foundBy": "ALL", "used": False},
        ],
    }
    # The 60 days come from the case that was sent, so the number has a source.
    assert body["explanation"]["flags"] == []


def test_a_case_that_was_not_sent_or_an_answer_resting_on_nothing_is_refused(ask) -> None:
    question = "Công ty từng trượt vì gì?"
    unknown = {"found": True, "answer": "Từng trượt vì giá.", "citations": [], "caseIds": ["l9"]}
    nothing = {"found": True, "answer": "Từng trượt vì giá.", "citations": [], "caseIds": []}

    assert ask(question, unknown, lossCases=CASES)[0].status_code == 502
    assert ask(question, nothing, lossCases=CASES)[0].status_code == 502
    # Without cases a question about experience still gets an answer, and the scope says none was there to read.
    none_found = {"found": False, "answer": "Chưa có ca trượt nào được ghi lại.", "citations": []}
    body = ask(question, none_found)[0].json()
    assert body["explanation"]["experience"] == {"casesSearched": 0, "cases": []}


def test_from_many_cases_only_the_ones_that_share_words_with_the_question_are_sent(ask) -> None:
    others = [
        {"id": f"x{n}", "title": f"Ca số {n}", "category": "Xây lắp", "reason": "Giá chào cao hơn giá gói thầu.",
         "lesson": "Rà đơn giá."}
        for n in range(8)
    ]
    reply = {"found": True, "answer": "Từng trượt vì bảo lãnh hết hạn.", "citations": [], "caseIds": ["l1"]}

    response, llm = ask("Từng trượt vì bảo lãnh chưa?", reply, lossCases=[*others, CASES[0]])

    sent = [case["id"] for case in llm.data[0]["lossCases"]]
    assert sent[0] == "l1" and len(sent) <= 5
    experience = response.json()["explanation"]["experience"]
    assert experience["casesSearched"] == 9 and experience["cases"][0]["foundBy"] == "TEXT"


def test_other_questions_and_the_page_search_never_show_the_cases_or_the_ids_to_the_model(
    ask, client: TestClient, use_llm, context: dict,
) -> None:
    ids = {"companyId": "0b0e1c6e-8f0a-4c56-9f6e-1d2c3b4a5f60", "tenderId": "7a1f0d3c-2b4e-4a6f-8c9d-0e1f2a3b4c5d"}
    reply = {"found": True, "answer": "Lấy từ E-TBMT.", "citations": [ROW]}

    response, llm = ask("Giá trị bảo đảm dự thầu?", reply, lossCases=CASES, **ids)

    assert "experience" not in response.json()["explanation"]
    assert not {"lossCases", "companyId", "tenderId"} & set(llm.data[0])
    assert CASE_NOTE not in llm.instructions[0]
    app.dependency_overrides[uses_clause_search] = lambda: False
    paged = use_llm({"found": False, "answer": "Chưa tìm thấy.", "citations": []})
    body = {"question": "Công ty từng trượt vì gì?", "context": context, "pages": [], "lossCases": CASES} | ids
    assert client.post("/v1/answers", json=body).status_code == 200
    assert not {"lossCases", "companyId", "tenderId"} & set(paged.data[0])


def test_a_second_answer_that_only_stops_quoting_the_instruction_does_not_replace_the_first(ask) -> None:
    general = {"found": True, "answer": "Giá trị được quy định tại E-BDL.", "citations": [INSTRUCTION]}
    off_topic = {"found": True, "answer": "Thời điểm đóng thầu theo E-TBMT.",
                 "citations": [{"page": 20, "quote": "Thời điểm đóng thầu là thời điểm quy định tại E-TBMT"}]}

    response, llm = ask("Giá trị bảo đảm dự thầu là bao nhiêu?", general, off_topic)

    assert response.json()["answer"] == "Giá trị được quy định tại E-BDL."
    assert response.json()["explanation"]["flags"] == ["PAIRED_ROW_NOT_CITED"]


def test_a_second_answer_that_comes_after_the_time_is_up_is_dropped(ask, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(by_clause, "ANSWER_SECONDS", 0.2)
    general = {"found": True, "answer": "Giá trị được quy định tại E-BDL.", "citations": [INSTRUCTION]}
    late = {"found": True, "answer": "Giá trị lấy từ E-TBMT.", "citations": [INSTRUCTION, ROW], "seconds": 0.6}
    started = time.monotonic()

    response, llm = ask("Giá trị bảo đảm dự thầu là bao nhiêu?", general, late)

    assert time.monotonic() - started < 0.5
    assert response.json()["answer"] == "Giá trị được quy định tại E-BDL."
    assert response.json()["explanation"]["flags"] == ["PAIRED_ROW_NOT_CITED"]


def test_a_stray_case_id_is_ignored_when_no_case_was_sent(ask) -> None:
    reply = {"found": True, "answer": "Lấy từ E-TBMT.", "citations": [ROW], "caseIds": ["I/18.2"]}

    response, _ = ask("Giá trị bảo đảm dự thầu?", reply, lossCases=CASES)

    assert response.status_code == 200 and "experience" not in response.json()["explanation"]
    assert "caseIds" not in response.json()


def test_a_number_from_a_case_the_answer_did_not_use_has_no_source(ask) -> None:
    reply = {"found": True, "answer": "Hiệu lực phải từ 90 ngày.", "citations": [ROW], "caseIds": []}

    response, _ = ask("Công ty từng trượt vì gì ở phần bảo lãnh?", reply, lossCases=CASES)

    # 90 days is in case l1, which the answer does not name, and not in the quote.
    assert "NUMBER_WITHOUT_QUOTE" in response.json()["explanation"]["flags"]


@pytest.mark.parametrize(("question", "about_the_past"), [
    ("Công ty từng trượt vì gì ở phần bảo lãnh?", True),
    ("cong ty tung truot vi sao", True),
    ("Rút kinh nghiệm gì từ các gói trước?", True),
    ("Có bài học nào về hợp đồng tương tự không?", True),
    ("Yêu cầu kinh nghiệm hợp đồng tương tự là gì?", False),
    ("Từng thành viên liên danh phải nộp gì?", False),
    ("Trượt thì bao giờ lấy lại tiền bảo lãnh?", False),
    ("Gói này yêu cầu kinh nghiệm bao nhiêu hợp đồng tương tự?", False),
])
def test_only_a_question_about_what_happened_before_asks_for_experience(question: str, about_the_past: bool) -> None:
    assert asks_for_experience(question) is about_the_past


def test_a_general_question_over_many_cases_still_gets_the_first_ones_listed() -> None:
    cases = [LossCase(id=f"x{n}", title=f"Ca số {n}", category="Xây lắp", reason="Giá chào cao.", lesson="Rà đơn giá.")
             for n in range(8)]

    picked = pick_cases("Rút ra được gì?", cases)

    assert [(one.case.id, one.found_by) for one in picked] == [(f"x{n}", "LISTED") for n in range(5)]


def test_a_model_that_writes_null_for_the_cases_is_not_asked_twice(ask) -> None:
    reply = {"found": True, "answer": "Lấy từ E-TBMT.", "citations": [ROW], "caseIds": None}

    response, llm = ask("Giá trị bảo đảm dự thầu?", reply)

    assert response.status_code == 200 and len(llm.instructions) == 1


def test_the_first_answer_is_held_to_the_time_too(ask, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(by_clause, "ANSWER_SECONDS", 0.2)
    late = {"found": True, "answer": "Lấy từ E-TBMT.", "citations": [ROW], "seconds": 0.8}
    started = time.monotonic()

    response, _ = ask("Giá trị bảo đảm dự thầu?", late)

    assert time.monotonic() - started < 0.6 and response.status_code == 504


def test_a_second_answer_that_drops_the_old_case_of_the_first_does_not_replace_it(ask) -> None:
    question = "Công ty từng trượt vì gì ở phần giá trị bảo đảm dự thầu?"
    first = {"found": True, "answer": "Từng trượt vì bảo lãnh 60 ngày. Giá trị theo E-BDL.",
             "citations": [INSTRUCTION], "caseIds": ["l1"]}
    second = {"found": True, "answer": "Giá trị lấy từ E-TBMT.", "citations": [INSTRUCTION, ROW]}

    response, llm = ask(question, first, second, lossCases=CASES)

    body = response.json()
    assert len(llm.instructions) == 2 and body["answer"] == first["answer"] and body["caseIds"] == ["l1"]


def test_today_is_the_day_in_vietnam_where_a_law_starts_and_ends(monkeypatch: pytest.MonkeyPatch) -> None:
    class Clock(datetime):
        @classmethod
        def now(cls, tz=None):  # noqa: ANN001, ANN206 - the signature of datetime.now
            return datetime(2026, 12, 31, 23, 30, tzinfo=UTC).astimezone(tz)

    monkeypatch.setattr(by_clause, "datetime", Clock)

    assert by_clause._today() == date(2027, 1, 1)
