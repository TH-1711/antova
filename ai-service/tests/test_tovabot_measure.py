"""The measuring command: what it counts as right. The model here is a fake one."""

from typing import Any

import pytest

from app.config import Settings
from app.pipeline import tovabot
from app.pipeline.tovabot import Question, measure, summary
from tests.tender_text import tender_pages

ROW_18_2 = {"page": 40, "quote": "Giá trị bảo đảm dự thầu: [Hệ thống trích xuất từ E-TBMT]"}


class Fake:
    def __init__(self, reply: dict[str, Any]) -> None:
        self.reply = reply

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        return output.model_validate(self.reply)


def run(monkeypatch: pytest.MonkeyPatch, reply: dict[str, Any], question: Question) -> list[dict]:
    monkeypatch.setattr(tovabot, "answering_model", lambda settings: Fake(reply))
    monkeypatch.setattr(tovabot, "rewriting_model", lambda settings: None)
    return measure(tender_pages(), [question], Settings(mode="mock"))


def test_an_answer_is_right_when_it_has_the_words_and_cites_the_page(monkeypatch: pytest.MonkeyPatch) -> None:
    question = Question("Giá trị bảo đảm dự thầu?", sent=[[40]], cite=[[40]], words=["E-TBMT"])
    reply = {"found": True, "answer": "Giá trị lấy từ E-TBMT.", "citations": [ROW_18_2]}

    rows = run(monkeypatch, reply, question)

    assert [(row["search"], row["right"], row["has_pages"]) for row in rows] == [
        ("pages", True, True), ("clauses", True, True),
    ]
    assert rows[1]["explanation"]["flags"] == ["VALUE_LEFT_BLANK"]
    assert summary(rows).splitlines()[1].startswith("clauses: đúng 1/1, gửi đủ trang 1/1, câu sai [], lượt có cờ 1")


def test_a_missing_word_a_missing_page_or_a_refused_quote_is_wrong(monkeypatch: pytest.MonkeyPatch) -> None:
    question = Question("Giá trị bảo đảm dự thầu?", cite=[[40]], words=["E-TBMT"])
    no_word = {"found": True, "answer": "Xem bảng dữ liệu.", "citations": [ROW_18_2]}
    other_page = {"found": True, "answer": "Lấy từ E-TBMT.", "citations": [{"page": 18, "quote": "tại E-BDL"}]}
    made_up = {"found": True, "answer": "Lấy từ E-TBMT.", "citations": [{"page": 40, "quote": "là 30 triệu đồng"}]}

    assert not any(row["right"] for row in run(monkeypatch, no_word, question))
    assert not any(row["right"] for row in run(monkeypatch, other_page, question))
    refused = run(monkeypatch, made_up, question)
    assert [row["error"] for row in refused] == ["ModelError", "ModelError"]
    assert not any(row["right"] for row in refused)


def test_without_a_real_model_the_command_stops(monkeypatch: pytest.MonkeyPatch) -> None:
    with pytest.raises(RuntimeError, match="ANTOVA_LLM_TOVABOT"):
        measure(tender_pages(), [], Settings(mode="mock"))


def test_a_word_is_matched_whole_so_ten_percent_does_not_pass_for_zero_percent(monkeypatch: pytest.MonkeyPatch) -> None:
    question = Question("Tăng giảm khối lượng tối đa bao nhiêu?", cite=[[40]], words=["0%"])
    ten = {"found": True, "answer": "Tối đa 10%.", "citations": [ROW_18_2]}
    zero = {"found": True, "answer": "Tối đa là 0%.", "citations": [ROW_18_2]}

    assert not any(row["right"] for row in run(monkeypatch, ten, question))
    assert all(row["right"] for row in run(monkeypatch, zero, question))
