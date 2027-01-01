"""REL-02: the mock requirements must give the demo dossier one failed and one unclear line."""

import re
from pathlib import Path
from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.etl.evidence import Evidence
from app.requirements import mock
from app.requirements.criteria import Criterion
from app.requirements.gate import check
from app.shared import Page

CODE = "IB2500123582"
HSMT = Path(__file__).parents[2] / "frontend" / "src" / "assets" / "sample" / f"0-HSMT_{CODE}.txt"
VALUE_FIELDS = ("metric", "op", "value", "unit")


def extracted(client: TestClient) -> list[dict[str, Any]]:
    body = client.post("/v1/requirement-extractions", json={"tenderCode": CODE}).json()
    assert body["mode"] == "MOCK"
    return body["requirements"]


def scored(client: TestClient, facts: list[dict[str, Any]]) -> dict[str, Any]:
    """The same JSON Spring Boot sends: thresholds of the extraction plus confirmed figures."""
    requirements = [
        {"id": f"r{index}", "page": item["page"], "severity": item["severity"]}
        | {name: item.get(name) for name in VALUE_FIELDS}
        for index, item in enumerate(extracted(client))
    ]
    response = client.post("/v1/score", json={"dossierId": "d1", "requirements": requirements, "facts": facts})
    assert response.status_code == 200, response.text
    return response.json()


def contract(value: int) -> dict[str, Any]:
    return {"field": "contract.similar_value", "value": value, "unit": "VND", "expiresOn": None, "missingDocs": []}


def sample_pages() -> list[Page]:
    parts = re.split(r"(?m)^=== Trang (\d+) ===\s*$", HSMT.read_text(encoding="utf-8"))
    return [Page(page=int(number), text=text) for number, text in zip(parts[1::2], parts[2::2], strict=True)]


def test_similar_contract_has_a_threshold(client: TestClient) -> None:
    first, second = extracted(client)
    assert "Giá trị hợp đồng tương tự" in first["name"]
    assert (first["metric"], first["op"], first["value"], first["unit"]) == (
        "similar_contract_value", ">=", 900_000_000, "VND",
    )
    assert second.get("value") is None
    assert second.get("metric") in (None, "bid_security_validity", "other")


def test_demo_figure_fails_the_contract_and_leaves_the_guarantee_unclear(client: TestClient) -> None:
    result = scored(client, [contract(720_000_000)])
    first, second = result["results"]
    assert (first["status"], first["severity"]) == ("khong_dat", "gay_loai")
    assert "720.000.000" in first["reason"] and "900.000.000" in first["reason"]
    assert second["status"] == "chua_ro"
    assert result["conclusion"] == "chua_nop_duoc"


@pytest.mark.parametrize(("facts", "status"), [
    ([], "chua_ro"), ([contract(900_000_000)], "dat"), ([contract(720_000_000), contract(950_000_000)], "dat"),
])
def test_contract_follows_the_confirmed_figures(client: TestClient, facts: list[dict], status: str) -> None:
    result = scored(client, facts)
    assert result["results"][0]["status"] == status
    assert result["conclusion"] == "can_bo_sung"


def test_mock_quotes_are_really_in_the_sample_tender() -> None:
    evidence = Evidence(sample_pages())
    for requirement in mock.requirements(CODE):
        assert evidence.problem(requirement.page, requirement.quote) is None, requirement.name


def test_mock_threshold_passes_the_gate() -> None:
    first = mock.requirements(CODE)[0]
    criterion = Criterion(
        name=first.name, group="kinh_nghiem", metric=first.metric, op=first.op, value=first.value, unit=first.unit,
        applies_to=[], documents=[], left_blank=False, page=first.page, quote=first.quote,
    )
    assert check(criterion, Evidence(sample_pages())).problem is None
