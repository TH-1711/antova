"""From confirmed figures and thresholds to Đạt, Không đạt, Chưa rõ. No model is involved."""

import subprocess
import sys
from datetime import date
from pathlib import Path
from typing import Any

import pytest

from app.model.score import Consequence, Evaluation, Fact, Rule
from app.service.scoring import evaluate, rank

TODAY = date(2027, 1, 1)


def rule(**changes: Any) -> Rule:
    values: dict[str, Any] = {
        "id": "R1", "field": "contract.similar_value", "op": ">=", "value": 900_000_000, "unit": "VND", "page": 51,
        "consequence": Consequence.REJECTED,
    }
    return Rule(**(values | changes))


def fact(**changes: Any) -> Fact:
    values: dict[str, Any] = {"field": "contract.similar_value", "value": 1_200_000_000, "unit": "VND"}
    return Fact(**(values | changes))


def one(checked: Rule, *facts: Fact) -> tuple[str, str | None]:
    [row] = evaluate([checked], facts, TODAY).results
    return row.status, row.severity


@pytest.mark.parametrize(("value", "status"), [(900_000_000, "dat"), (899_999_999, "khong_dat")])
def test_threshold_is_inclusive(value: int, status: str) -> None:
    assert one(rule(), fact(value=value))[0] == status


@pytest.mark.parametrize(("consequence", "severity"), [
    (Consequence.REJECTED, "gay_loai"), (Consequence.ADD_LATER, "bo_sung_sau"), (Consequence.READ_AGAIN, "sua_duoc"),
])
def test_severity_of_a_failure(consequence: Consequence, severity: str) -> None:
    assert one(rule(consequence=consequence), fact(value=1)) == ("khong_dat", severity)


@pytest.mark.parametrize("changes", [{"field": None}, {"op": None}, {"value": None}])
def test_a_requirement_in_words_is_never_passed(changes: dict[str, Any]) -> None:
    assert one(rule(**changes), fact()) == ("chua_ro", "can_doc_lai")


@pytest.mark.parametrize("facts", [
    [],
    [fact(field="finance.net_worth")],
    [fact(value=None)],
    [fact(unit=None)],
    [fact(unit="USD")],
    [fact(unit="ngày")],
    [fact(expires_on=date(2026, 12, 31))],
    [fact(missing_docs=["bien_ban_nghiem_thu"])],
])
def test_missing_or_doubtful_data_is_unclear(facts: list[Fact]) -> None:
    assert one(rule(), *facts) == ("chua_ro", "can_doc_lai")


def test_missing_documents_are_listed() -> None:
    [row] = evaluate([rule()], [fact(missing_docs=["bien_ban_nghiem_thu"])], TODAY).results
    assert row.missing_docs == ["bien_ban_nghiem_thu"]


def test_one_large_enough_contract_answers_the_value() -> None:
    small, large = fact(value=1, missing_docs=["x"]), fact()
    [row] = evaluate([rule()], [small, large], TODAY).results
    assert (row.status, row.missing_docs, row.page) == ("dat", [], 51)


def test_other_figures_that_disagree_are_unclear() -> None:
    revenue = rule(field="finance.avg_revenue")
    facts = [fact(field="finance.avg_revenue"), fact(field="finance.avg_revenue", value=1)]
    assert one(revenue, *facts)[0] == "chua_ro"


@pytest.mark.parametrize(("value", "unit", "status"), [
    (5, "tháng", "dat"), (3, "tháng", "khong_dat"), (4, "tháng", "chua_ro"), (120, "ngày", "dat"),
])
def test_durations(value: int, unit: str, status: str) -> None:
    checked = rule(field="x.days", value=120, unit="ngay")
    assert one(checked, fact(field="x.days", value=value, unit=unit))[0] == status


def test_a_count_needs_no_unit() -> None:
    checked = rule(field="personnel.key_count", value=3, unit="nguoi")
    assert one(checked, fact(field="personnel.key_count", value=3, unit=None))[0] == "dat"


@pytest.mark.parametrize(("facts", "conclusion"), [
    ([fact()], "san_sang_duyet"), ([], "can_bo_sung"), ([fact(value=1)], "chua_nop_duoc"),
])
def test_conclusion(facts: list[Fact], conclusion: str) -> None:
    assert evaluate([rule()], facts, TODAY).conclusion == conclusion


def test_no_requirement_is_not_ready() -> None:
    assert evaluate([], [], TODAY) == Evaluation(conclusion="can_bo_sung", results=[])


def test_rank_orders_by_weighted_sum_then_id() -> None:
    features = {"b": {"fit": 1.0}, "a": {"fit": 1.0}, "c": {"fit": 2.0, "unknown": 9.0}, "d": {}}
    assert rank(features, {"fit": 0.5}) == [("c", 1.0), ("a", 0.5), ("b", 0.5), ("d", 0)]


def test_the_scorer_loads_no_model_client() -> None:
    # A fresh interpreter: other tests have already imported the clients into this one.
    script = ("import sys, app.service.score_request\n"
              "print([m for m in sys.modules if m.startswith(('anthropic', 'app.llm.client', 'app.llm.fallback'))])")
    done = subprocess.run([sys.executable, "-c", script], cwd=Path(__file__).parents[2], capture_output=True,
                          text=True, check=True)
    assert done.stdout.strip() == "[]"


def test_score_endpoint_keeps_the_contract_names(client) -> None:
    body = {
        "dossierId": "HS1",
        "requirements": [{"id": "R1", "metric": "similar_contract_value", "op": ">=", "value": 900000000,
                          "unit": "VND", "page": 51, "severity": "Gây loại"},
                         {"id": "R2", "metric": "avg_revenue", "op": "==", "value": 1, "unit": "VND", "page": 2,
                          "severity": "Được bổ sung"},
                         {"id": "R3", "page": 3, "severity": "Cần làm rõ"}],
        "facts": [{"field": "contract.similar_value", "value": 100, "unit": "VND", "missingDocs": []},
                  {"field": "finance.avg_revenue", "value": 5, "unit": "VND"}],
    }
    reply = client.post("/v1/score", json=body).json()
    assert (reply["dossier_id"], reply["conclusion"]) == ("HS1", "chua_nop_duoc")
    assert set(reply["results"][0]) == {"requirement_id", "status", "severity", "reason", "page", "missing_docs"}
    assert [(r["status"], r["severity"]) for r in reply["results"]] == [
        ("khong_dat", "gay_loai"), ("chua_ro", "can_doc_lai"), ("chua_ro", "can_doc_lai")]
