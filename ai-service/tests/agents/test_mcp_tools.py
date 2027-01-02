"""Agents with a tool of an MCP server: what goes to the gateway, what the writer sees, and when nothing goes out."""

from collections.abc import Mapping
from dataclasses import replace
from typing import Any

import pytest
from langgraph.checkpoint.memory import InMemorySaver

from app.agents.sdk import Agent, McpTool, Task, check_agent, make_team, reply_task, run_task, start_task
from app.agents.teams.bid_team import finance
from app.agents.tools import list_expired
from app.llm.mock_llm import MockLlm
from app.model.run import UserReply
from app.repositories.run_repository import MemoryRuns
from app.service import run_service
from tests.agents.helpers import RecordingLlm, work

SAMPLE = {"note": "[Mẫu] Hợp đồng tương tự được công nhận"}


def contract_names(task: Task) -> Mapping[str, Any]:
    return {"tender": task.tender.code, "contracts": [fact.name for fact in task.facts if fact.kind == "CONTRACT"]}


CHECK_CONTRACTS = McpTool(
    name="check_contracts", server="ho_so", tool="doi_chieu_hop_dong", arguments=contract_names, sample=SAMPLE,
)
WITH_MCP = replace(finance, tools=(list_expired, CHECK_CONTRACTS))


class Gateway:
    """Stands where the real gateway stands, and remembers what it was asked."""

    def __init__(self, reply: Any = None, servers: tuple[str, ...] = ("ho_so",)) -> None:
        self.reply, self.servers = reply or {"matched": 2}, servers
        self.attached: list[tuple[str, str, str]] = []
        self.calls: list[tuple[str, str, str, Mapping[str, Any]]] = []

    def attach(self, agent: str, server: str, tool: str) -> None:
        if server not in self.servers:
            raise ValueError(f"MCP server {server} is not configured")
        self.attached.append((agent, server, tool))

    def call(self, agent: str, server: str, tool: str, arguments: Mapping[str, Any]) -> Any:
        self.calls.append((agent, server, tool, arguments))
        return self.reply


def run(agent: Agent, gateway: Gateway | None) -> RecordingLlm:
    model = RecordingLlm()

    def ask(level, instructions, data, output):
        return model.ask(instructions, data, output)

    team = make_team([agent], ask, InMemorySaver(), lambda *_: [], lambda *_: [], gateway)
    start_task(team, "t", agent.name, work())
    run_task(team, "t")
    return model


def test_the_tool_is_called_through_the_gateway_with_what_code_built_from_the_task() -> None:
    gateway = Gateway()

    model = run(WITH_MCP, gateway)

    agent, server, tool, arguments = gateway.calls[0]
    assert (agent, server, tool) == ("finance", "ho_so", "doi_chieu_hop_dong")
    assert gateway.attached == [("finance", "ho_so", "doi_chieu_hop_dong")]
    assert arguments["tender"] == work().tender.code and arguments["contracts"]
    # The writer reads the result next to the results of the tools of this service.
    assert model.data[0].tool_results["check_contracts"] == {"matched": 2}
    assert "list_expired" in model.data[0].tool_results


def test_a_tool_that_gave_no_result_does_not_stop_the_agent_from_writing() -> None:
    model = run(WITH_MCP, Gateway({"error": "SERVER_FAILED"}))

    assert model.calls[0] == "write" and model.data[0].tool_results["check_contracts"] == {"error": "SERVER_FAILED"}


def test_without_a_gateway_the_tool_gives_its_sample_and_nothing_leaves() -> None:
    model = run(WITH_MCP, None)
    view = check_agent(WITH_MCP)

    assert model.data[0].tool_results["check_contracts"] == SAMPLE
    assert view.status == "WAITING_USER" and view.draft


def test_the_tools_run_again_when_the_user_sends_the_draft_back() -> None:
    gateway = Gateway()
    model = RecordingLlm()
    team = make_team([WITH_MCP], lambda level, i, d, o: model.ask(i, d, o), InMemorySaver(), lambda *_: [],
                     lambda *_: [], gateway)
    start_task(team, "t", "finance", work())
    first = run_task(team, "t")

    reply_task(team, "t", UserReply(action="RETURN", version=first.version, text="Nêu rõ hợp đồng nào"))
    run_task(team, "t")

    assert len(gateway.calls) == 2


@pytest.mark.parametrize("tools", [
    (CHECK_CONTRACTS, replace(CHECK_CONTRACTS, tool="khac")),
    (list_expired, replace(CHECK_CONTRACTS, name="list_expired")),
    (replace(CHECK_CONTRACTS, name="Check Contracts"),),
])
def test_tools_of_one_agent_need_names_that_differ_and_are_snake_case(tools: tuple) -> None:
    with pytest.raises(ValueError, match="Tools of finance"):
        make_team([replace(finance, tools=tools)], MockLlm().ask, InMemorySaver(), lambda *_: [], lambda *_: [])


def test_a_tool_of_a_server_that_is_not_configured_stops_the_team_from_being_made() -> None:
    with pytest.raises(ValueError, match="ho_so"):
        make_team([WITH_MCP], MockLlm().ask, InMemorySaver(), lambda *_: [], lambda *_: [], Gateway(servers=()))


def test_mock_mode_never_uses_the_gateway_and_api_mode_refuses_to_run_on_samples(
    monkeypatch: pytest.MonkeyPatch,
) -> None:
    monkeypatch.setattr(run_service, "AGENTS", (WITH_MCP,))
    models = {"fast": MockLlm(), "smart": MockLlm()}
    gateway = Gateway()

    mock = run_service.RunService("MOCK", models, MemoryRuns(), InMemorySaver(), remote=gateway)
    mock.close()
    with pytest.raises(RuntimeError, match="ANTOVA_MCP_SERVERS"):
        run_service.RunService("API", models, MemoryRuns(), InMemorySaver(), remote=None)
    live = run_service.RunService("API", models, MemoryRuns(), InMemorySaver(), remote=gateway)
    live.close()

    # Only the api service attached the tool: the mock one was never given the gateway.
    assert gateway.attached == [("finance", "ho_so", "doi_chieu_hop_dong")]
