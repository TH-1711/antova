"""Approved check templates run through POST /v1/score, with the body exactly as Spring Boot sends it.

The real endpoint and rules are used, nothing is replaced. No model is called.
"""

from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.core.rules import load_file

# The figures a metric template may name, and the capability field each one is compared with.
TEMPLATE_METRICS = {
    "avg_revenue": "finance.avg_revenue",
    "net_worth": "finance.net_worth",
    "similar_contract_value": "contract.similar_value",
    "similar_contract_count": "contract.similar_count",
    "key_personnel_count": "personnel.key_count",
}
UNITS = {
    "avg_revenue": "VND", "net_worth": "VND", "similar_contract_value": "VND",
    "similar_contract_count": "hop_dong", "key_personnel_count": "nguoi",
}


def requirement(**changes: Any) -> dict[str, Any]:
    values: dict[str, Any] = {
        "id": "t1:r1", "metric": "similar_contract_value", "op": ">=", "value": 900_000_000, "unit": "VND",
        "page": 51, "severity": "Gây loại",
    }
    return values | changes


def fact(metric: str, value: int) -> dict[str, Any]:
    return {"field": TEMPLATE_METRICS[metric], "value": value, "unit": UNITS[metric], "expiresOn": None,
            "missingDocs": []}


def send(client: TestClient, requirements: list[dict[str, Any]], facts: list[dict[str, Any]]) -> dict[str, Any]:
    body = {"dossierId": "00000000-0000-4000-8000-000000000001", "requirements": requirements, "facts": facts}
    response = client.post("/v1/score", json=body)
    assert response.status_code == 200, response.text
    return response.json()


def test_the_five_template_metrics_are_the_ones_the_core_can_compare() -> None:
    assert load_file("fields")["metrics"] == TEMPLATE_METRICS


@pytest.mark.parametrize("metric", sorted(TEMPLATE_METRICS))
@pytest.mark.parametrize(("op", "has", "status"), [
    (">=", 10, "dat"),
    (">=", 11, "dat"),
    (">=", 9, "khong_dat"),
    ("<=", 10, "dat"),
    ("<=", 9, "dat"),
    ("<=", 11, "khong_dat"),
])
def test_both_operators_decide_against_the_threshold(
        client: TestClient, metric: str, op: str, has: int, status: str) -> None:
    sent = requirement(metric=metric, op=op, value=10, unit=UNITS[metric])
    [row] = send(client, [sent], [fact(metric, has)])["results"]
    assert (row["requirement_id"], row["status"]) == ("t1:r1", status)


@pytest.mark.parametrize("changes", [
    {"metric": None, "op": None, "value": None, "unit": None},  # a group template
    {"metric": None, "op": None, "value": None},
    {"value": None, "unit": None},  # the user rewrote the condition
    {"op": None},  # the dossier asks for the opposite direction of the template
])
def test_without_a_comparable_threshold_the_row_is_unclear(client: TestClient, changes: dict[str, Any]) -> None:
    [row] = send(client, [requirement(**changes)], [fact("similar_contract_value", 2_000_000_000)])["results"]
    assert (row["status"], row["page"]) == ("chua_ro", 51)


def test_no_confirmed_figure_is_unclear_not_failed(client: TestClient) -> None:
    [row] = send(client, [requirement()], [])["results"]
    assert row["status"] == "chua_ro"


def test_every_id_comes_back_unchanged_even_when_one_requirement_is_sent_twice(client: TestClient) -> None:
    ids = [
        "0b0f4b7e-6a53-4d0c-9a5a-1f3f3a1e0001:0b0f4b7e-6a53-4d0c-9a5a-1f3f3a1e0002",
        "t2|r1",
        "mẫu kiểm #3 / yêu cầu 1",
    ]
    sent = [requirement(id=ids[0]), requirement(id=ids[1], op="<="), requirement(id=ids[2], metric=None)]
    rows = send(client, sent, [fact("similar_contract_value", 1_200_000_000)])["results"]
    assert [(row["requirement_id"], row["status"]) for row in rows] == [
        (ids[0], "dat"), (ids[1], "khong_dat"), (ids[2], "chua_ro"),
    ]
