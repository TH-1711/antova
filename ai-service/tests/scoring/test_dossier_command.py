"""The command that scores a dossier from files: reading files, building conditions, ids across files."""

from pathlib import Path
from typing import Any

import pytest

from app.model.score import Conclusion, Reason
from app.errors import MissingDocument
from app.pipeline import dossier
from app.pipeline.dossier import read_conditions, read_file, read_tender_file, render, score_files
from tests.conftest import FakeLlm
from tests.scoring.helpers import page

SECURITY = "Giá trị bảo đảm dự thầu: 115.000.000 VND"


def criterion(**changes: Any) -> dict[str, Any]:
    return {"name": "Giá trị bảo đảm dự thầu", "group": "bao_dam_du_thau", "metric": "bid_security_value", "op": "==",
            "value": 115_000_000, "unit": "VND", "appliesTo": [], "documents": [], "leftBlank": False, "page": 1,
            "quote": SECURITY} | changes


def test_text_file_keeps_empty_pages_so_numbers_stay_right(tmp_path: Path) -> None:
    path = tmp_path / "a.txt"
    path.write_text("one\f\fthree", encoding="utf-8")
    assert [(p.file, p.page, p.text) for p in read_file(path)] == [
        ("a.txt", 1, "one"), ("a.txt", 2, ""), ("a.txt", 3, "three")]


@pytest.mark.parametrize(("metric", "op"), [("bid_security_value", ">="), ("license_term", "==")])
def test_a_plain_bid_security_amount_is_a_minimum(metric: str, op: str) -> None:
    [condition] = read_conditions([[page(SECURITY, "ii.txt")]], FakeLlm({"criteria": [criterion(metric=metric)]}))
    assert (condition.id, condition.op, condition.file) == ("Y001", op, "ii.txt")


def test_ids_continue_across_files_and_scans_are_doubtful() -> None:
    files = [[page(SECURITY, "ii.txt")], [page(SECURITY, "iii.pdf", scanned=True)]]
    first, second = read_conditions(files, FakeLlm({"criteria": [criterion()]}))
    assert (first.id, first.problem) == ("Y001", None)
    assert (second.id, second.problem) == ("Y002", Reason.REQUIREMENT_DOUBTFUL)


def test_guarantee_of_another_tender_is_ignored_and_shown() -> None:
    conditions = read_conditions([[page(SECURITY, "ii.txt")]], FakeLlm({"criteria": [criterion()]}))
    llm = FakeLlm({"readings": []})
    result = score_files("IB2600642489", conditions, [page("Gói IB2600634363", "cu.txt")], [], llm)
    assert (result.conclusion, llm.data) == (Conclusion.INCOMPLETE, [])
    assert "thuộc gói khác: cu.txt" in render(result)


def test_bid_price_never_reaches_the_model() -> None:
    conditions = read_conditions([[page(SECURITY, "ii.txt")]], FakeLlm({"criteria": [criterion()]}))
    llm = FakeLlm({"readings": []})
    score_files("IB2600642489", conditions, [page("Giá dự thầu: 7.450.000.000 VND", "don.txt")], [], llm)
    assert "7.450" not in str(llm.data)


def test_a_tender_file_without_a_readable_page_stops_the_command(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(dossier, "read_file", lambda _: [])
    with pytest.raises(MissingDocument, match="hsmt.pdf"):
        read_tender_file(tmp_path / "hsmt.pdf")
