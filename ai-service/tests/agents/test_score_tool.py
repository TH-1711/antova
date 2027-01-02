"""Agents read what the scorer says about their own requirements before they write."""

from typing import Any

import pytest
from fastapi.testclient import TestClient

from app.agents.teams.bid_team import AGENTS
from app.agents.tools import score_results
from app.model.run import UserReply
from app.model.score import ScoreRequest
from app.service.score_request import score_request
from tests.agents.helpers import RecordingLlm, closing, request, sample, wait_idle

REVENUE = {"id": "r-revenue", "group": "tai_chinh", "name": "Doanh thu bình quân", "page": 50,
           "condition": "Từ 5 tỷ đồng trở lên", "quote": "Doanh thu bình quân tối thiểu 5 tỷ đồng"}
GUARANTEE = {"id": "r-guarantee", "group": "bao_dam_du_thau", "name": "Bảo đảm dự thầu", "page": 23,
             "condition": "Hiệu lực 120 ngày", "quote": "Bảo đảm dự thầu có hiệu lực 120 ngày"}
WORDS_ONLY = {"group": "kinh_nghiem", "name": "Uy tín nhà thầu", "page": 51, "condition": "Không vi phạm",
              "quote": "Nhà thầu không vi phạm hợp đồng"}


def score(revenue: int) -> dict[str, Any]:
    """The scoring input as the backend sends it to /v1/score: the whole bid, every department."""
    return {
        "dossierId": "d1",
        "requirements": [
            {"id": "r-revenue", "metric": "avg_revenue", "op": ">=", "value": 5_000_000_000, "unit": "VND",
             "page": 50, "severity": "Gây loại"},
            {"id": "r-guarantee", "page": 23, "severity": "Gây loại"},
        ],
        "facts": [{"field": "finance.avg_revenue", "value": revenue, "unit": "VND"}],
    }


def wanted(*agents: str, **changes: Any) -> Any:
    return request(*agents, requirements=[REVENUE, WORDS_ONLY, GUARANTEE], **changes)


def written(model: RecordingLlm) -> list[Any]:
    return [data for kind, data in zip(model.calls, model.data, strict=True) if kind == "write"]


def test_every_agent_has_the_tool() -> None:
    assert all(score_results in agent.tools for agent in AGENTS)


def test_the_writer_reads_the_verdict_on_each_of_its_requirements_by_the_number_it_sees(open_service) -> None:
    model = RecordingLlm()
    service, asked = open_service(model), wanted("finance", score=score(4_000_000_000))
    wait_idle(service, service.start_run(asked).id, asked.company_id)

    seen = written(model)[0]
    result = seen.tool_results["score_results"]

    # finance owns the first two requirements. The second has no id, so the scorer never saw it.
    assert [requirement.name for requirement in seen.context.requirements] == ["Doanh thu bình quân", "Uy tín nhà thầu"]
    assert result["scored"] is True and [row["number"] for row in result["results"]] == [1]
    assert result["results"][0]["status"] == "khong_dat" and result["results"][0]["severity"] == "gay_loai"
    assert set(result["results"][0]) == {"number", "status", "severity", "reason", "missingDocs"}


def test_each_line_is_the_line_of_the_scoring_command_for_the_same_input(open_service) -> None:
    model = RecordingLlm()
    service, asked = open_service(model), wanted("finance", "legal", score=score(6_000_000_000))
    wait_idle(service, service.start_run(asked).id, asked.company_id)

    scored = {row.requirement_id: row for row in score_request(ScoreRequest.model_validate(score(6_000_000_000))).results}
    by_kind = {data.kind: data.tool_results["score_results"]["results"] for data in written(model)}

    finance, legal = by_kind["CAPABILITY"][0], by_kind["COVER_LETTER"][0]
    assert (finance["status"], finance["reason"]) == (scored["r-revenue"].status, scored["r-revenue"].reason)
    assert finance["status"] == "dat"
    # The other department's line is not shown to this one.
    assert (legal["number"], legal["status"]) == (1, scored["r-guarantee"].status)
    assert len(by_kind["CAPABILITY"]) == len(by_kind["COVER_LETTER"]) == 1


def test_without_a_score_the_agent_is_told_so_and_writes_as_before(open_service) -> None:
    model = RecordingLlm()
    service, asked = open_service(model), wanted("finance")
    run = wait_idle(service, service.start_run(asked).id, asked.company_id)

    assert written(model)[0].tool_results["score_results"] == {"scored": False}
    assert run.tasks[0].status == "WAITING_USER" and run.tasks[0].draft


def test_a_reply_with_a_new_score_is_scored_again_before_the_rewrite(open_service) -> None:
    model = RecordingLlm()
    service, asked = open_service(model), wanted("finance", score=score(4_000_000_000))
    run = wait_idle(service, service.start_run(asked).id, asked.company_id)
    version = run.tasks[0].version

    reply = UserReply(action="RETURN", version=version, text="Đã bổ sung doanh thu", score=score(6_000_000_000))
    service.reply(run.id, asked.company_id, "finance", reply)
    wait_idle(service, run.id, asked.company_id)

    statuses = [data.tool_results["score_results"]["results"][0]["status"] for data in written(model)]
    assert statuses[0] == "khong_dat" and statuses[-1] == "dat"


def test_a_reply_without_a_score_keeps_the_one_the_run_started_with(open_service) -> None:
    model = RecordingLlm()
    service, asked = open_service(model), wanted("finance", score=score(4_000_000_000))
    run = wait_idle(service, service.start_run(asked).id, asked.company_id)

    service.reply(run.id, asked.company_id, "finance", UserReply(action="RETURN", version=run.tasks[0].version, text="Viết gọn"))
    wait_idle(service, run.id, asked.company_id)

    assert written(model)[-1].tool_results["score_results"]["results"][0]["status"] == "khong_dat"


def test_the_sample_draft_marks_what_failed_and_drops_the_mark_once_it_passes(open_service) -> None:
    """With no model, the flow from a failed line to a rewritten draft can still be followed."""
    service, asked = open_service(RecordingLlm()), wanted("finance", score=score(4_000_000_000))
    run = wait_idle(service, service.start_run(asked).id, asked.company_id)
    first = run.tasks[0].draft

    reply = UserReply(action="RETURN", version=run.tasks[0].version, text="Đã bổ sung", score=score(6_000_000_000))
    service.reply(run.id, asked.company_id, "finance", reply)
    second = wait_idle(service, run.id, asked.company_id).tasks[0].draft

    mark = "[Cần bổ sung: Doanh thu bình quân chưa đạt theo kết quả chấm]"
    assert mark in first and mark not in second


def test_the_tool_is_in_the_log_of_the_run(open_service) -> None:
    service, asked = open_service(RecordingLlm()), wanted("finance", score=score(4_000_000_000))
    run = wait_idle(service, service.start_run(asked).id, asked.company_id)

    tools = [event.data["tool"] for event in service.events(run.id, asked.company_id, 0, 500).events if event.kind == "TOOL_CALLED"]

    assert "score_results" in tools


@pytest.mark.parametrize("with_score", [True, False])
def test_the_backend_may_send_ids_and_the_scoring_input_or_leave_them_out(client: TestClient, with_score: bool) -> None:
    body = sample() | {
        "companyId": "00000000-0000-4000-8000-0000000000a1", "bidId": f"00000000-0000-4000-8000-0000000000b{int(with_score)}",
        "closingAt": closing(), "agents": ["finance"], "requirements": [REVENUE, WORDS_ONLY, GUARANTEE],
    }
    if with_score:
        body["score"] = score(4_000_000_000) | {"facts": [
            {"field": "finance.avg_revenue", "value": 4_000_000_000, "unit": "VND", "expiresOn": None, "missingDocs": []}]}

    started = client.post("/v1/agent-runs", json=body)

    assert started.status_code == 202, started.text
    refused = client.post("/v1/agent-runs", json=body | {"bidId": "00000000-0000-4000-8000-0000000000b9",
                                                         "score": {"dossierId": "d", "requirements": "x", "facts": []}})
    assert refused.status_code == 422
