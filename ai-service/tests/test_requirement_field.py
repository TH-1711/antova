"""Loại yêu cầu (field): danh sách đóng, giống nhau ở cả ba phần, và loại lạ không làm hỏng lần trích."""

import json
import re
from pathlib import Path
from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.llm.providers import Usage
from app.llm.replies import Reply, parse
from app.llm.retry import FailedCall
from app.llm.schema import strict_schema
from app.requirements.schemas import FIELDS, ExtractionOutput
from app.requirements.service import INSTRUCTIONS

ROOT = Path(__file__).parents[2]
BACKEND = ROOT / "backend/src/main/java/vn/antova/aihub/entity/RequirementField.java"
FRONTEND = ROOT / "frontend/src/lib/requirementFields.ts"
PAGES = [{"page": 3, "text": "Bảo lãnh dự thầu có hiệu lực 150 ngày"}]
VALID = {
    "name": "Bảo lãnh", "condition": ">= 150 ngày", "page": 3, "quote": "hiệu lực 150 ngày", "severity": "Gây loại",
}


def extract(client: TestClient) -> Any:
    return client.post("/v1/requirement-extractions", json={"tenderCode": "IB1", "pages": PAGES})


@pytest.mark.parametrize("path", [BACKEND, FRONTEND], ids=["backend", "frontend"])
def test_other_parts_use_the_same_list(path: Path) -> None:
    codes = re.findall(r"""["']([a-z_]+\.[a-z_]+)["']""", path.read_text(encoding="utf-8"))
    assert sorted(codes) == sorted(FIELDS)


def test_list_covers_the_answer_key() -> None:
    dossiers = json.loads((ROOT / "seed/dap_an.json").read_text(encoding="utf-8"))
    assert {r["field"] for d in dossiers for r in d["requirements"]} <= set(FIELDS)


@pytest.mark.parametrize("field", FIELDS)
def test_known_field_is_explained_to_the_model_and_kept(client: TestClient, use_llm, field: str) -> None:
    assert f"{field} là " in INSTRUCTIONS
    use_llm({"requirements": [VALID | {"field": field}]})
    body = extract(client).json()
    assert body["mode"] == "API"
    assert body["requirements"][0]["field"] == field


@pytest.mark.parametrize("extra", [
    {}, {"field": None}, {"field": ""}, {"field": "bid_security"}, {"field": "company.profit"},
    {"field": 5}, {"field": ["bid_security.days"]},
])
def test_missing_or_unknown_field_is_left_empty(client: TestClient, use_llm, extra: dict[str, Any]) -> None:
    use_llm({"requirements": [VALID | extra, VALID | {"field": "bid_security.days"}]})
    response = extract(client)
    assert response.status_code == 200
    assert [r["field"] for r in response.json()["requirements"]] == [None, "bid_security.days"]


def test_unknown_field_does_not_excuse_an_invented_quote(client: TestClient, use_llm) -> None:
    use_llm({"requirements": [VALID | {"field": "company.profit", "quote": "hiệu lực 180 ngày"}]})
    assert extract(client).status_code == 502


@pytest.mark.parametrize("missing", ["page", "quote"])
def test_missing_page_or_quote_still_fails(missing: str) -> None:
    item = {key: value for key, value in VALID.items() if key != missing} | {"field": "bid_security.days"}
    reply = Reply("stop", json.dumps({"requirements": [item]}), Usage())
    with pytest.raises(FailedCall) as failed:
        parse(reply, ExtractionOutput)
    assert failed.value.code == "wrong_shape"


def test_model_must_answer_field_from_the_list_or_null() -> None:
    requirement = strict_schema(ExtractionOutput)["$defs"]["Requirement"]
    assert "field" in requirement["required"]
    assert requirement["properties"]["field"] == {"anyOf": [{"enum": list(FIELDS), "type": "string"}, {"type": "null"}]}
