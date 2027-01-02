"""The legal agent and the law server of this service: what it asks, and what it is given to write from."""

from datetime import date
from typing import Any

from langgraph.checkpoint.memory import InMemorySaver

from app.agents.sdk import Task, make_team, run_task, start_task
from app.agents.teams.bid_team import AGENTS, legal
from app.agents.tools import cited_law_codes, law_validity
from app.embedding.laws import Law
from app.embedding.store import MemoryIndex
from app.mcp.law_server import LAW_VALIDITY, LAWS_SERVER, MAX_CODES, LawValidity
from app.repositories.run_repository import MemoryRuns
from app.service.run_service import RunService
from app.shared import SourcedRequirement
from tests.agents.helpers import RecordingLlm, law_tools, request, sample, wait_idle, work

DECREE, OLD_DECREE = "24/2024/NĐ-CP", "63/2014/NĐ-CP"
CITING = {
    "group": "hop_le", "name": "Tư cách hợp lệ", "page": 12,
    "condition": "Đáp ứng Điều 5 của Luật Đấu thầu",
    "quote": f"Nhà thầu có tư cách hợp lệ theo Nghị định số {DECREE} và Nghị định số {OLD_DECREE}",
}


def store() -> MemoryIndex:
    index = MemoryIndex()
    index.save_law(Law("l1", DECREE, "Nghị định về lựa chọn nhà thầu", date(2024, 2, 27)))
    index.save_law(Law("l2", OLD_DECREE, "Nghị định cũ", date(2014, 8, 15), date(2024, 2, 26)))
    return index


def citing_work() -> Any:
    # A law named only in a requirement of another department is not the legal agent's to ask about.
    elsewhere = {"group": "tai_chinh", "name": "Thuế", "page": 3, "condition": "x", "quote": "Thông tư số 80/2021/TT-BTC"}
    return work(requirements=[*sample()["requirements"], CITING, elsewhere])


def _sourced(requirement: dict[str, Any]) -> SourcedRequirement:
    return SourcedRequirement.model_validate({key: value for key, value in requirement.items() if key != "group"})


def write_as_legal(remote: Any) -> RecordingLlm:
    model = RecordingLlm()
    team = make_team([legal], lambda level, i, d, o: model.ask(i, d, o), InMemorySaver(), lambda *_: [],
                     lambda *_: [], remote)
    start_task(team, "t", "legal", citing_work())
    run_task(team, "t")
    return model


def test_only_the_legal_agent_has_the_tool() -> None:
    assert [agent.name for agent in AGENTS if law_validity in agent.tools] == ["legal"]
    assert (law_validity.server, law_validity.tool) == (LAWS_SERVER, LAW_VALIDITY)


def test_what_is_sent_is_the_codes_the_requirements_name_and_today_nothing_else() -> None:
    context = citing_work()
    task = Task(
        tender=context.tender, requirements=[_sourced(CITING)], facts=context.facts, fact_kinds=("DOCUMENT",),
        today=date(2026, 6, 1),
    )

    assert cited_law_codes(task) == {"codes": [DECREE, OLD_DECREE, "Luật Đấu thầu"], "asOf": "2026-06-01"}
    many = _sourced(CITING | {"quote": " ".join(f"Nghị định số {number}/2020/NĐ-CP;" for number in range(1, 80))})
    assert len(cited_law_codes(task.model_copy(update={"requirements": (many,)}))["codes"]) == MAX_CODES


def test_the_writer_reads_whether_each_document_its_requirements_name_is_in_force() -> None:
    model = write_as_legal(law_tools(store()))

    result = model.data[0].tool_results["law_validity"]
    assert {law["code"]: law["status"] for law in result["laws"]} == {
        DECREE: "IN_FORCE", OLD_DECREE: "NOT_IN_FORCE", "Luật Đấu thầu": "NOT_LOADED",
    }
    assert date.fromisoformat(result["asOf"])
    assert {"list_missing_kinds", "list_expired"} <= set(model.data[0].tool_results)


def test_without_the_gateway_the_writer_reads_the_sample_which_has_the_shape_of_a_real_answer() -> None:
    model = write_as_legal(None)

    assert model.data[0].tool_results["law_validity"] == law_validity.sample
    assert "[Mẫu]" in law_validity.sample["laws"][0]["title"]
    assert LawValidity.model_validate(law_validity.sample).model_dump(mode="json", by_alias=True) == law_validity.sample


def test_a_run_in_api_mode_gives_the_legal_agent_the_answer_of_the_law_server() -> None:
    model = RecordingLlm()
    service = RunService("API", {"fast": model, "smart": model}, MemoryRuns(), InMemorySaver(), remote=law_tools(store()))
    asked = request("legal", requirements=[*sample()["requirements"], CITING])

    run = service.start_run(asked)
    done = wait_idle(service, run.id, asked.company_id)
    service.close()

    assert done.tasks[0].status == "WAITING_USER" and done.tasks[0].draft
    written = next(data for kind, data in zip(model.calls, model.data, strict=True) if kind == "write")
    assert {law["code"]: law["status"] for law in written.tool_results["law_validity"]["laws"]}[OLD_DECREE] == "NOT_IN_FORCE"
