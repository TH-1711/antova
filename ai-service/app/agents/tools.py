"""Tools are plain functions: read a Task, return JSON. A tool of an MCP server is declared with what it is sent."""

from pydantic import JsonValue

from app.agents.agent import McpTool, Task
from app.etl.laws import find_law_citations
from app.mcp.law_server import LAW_VALIDITY, LAWS_SERVER, MAX_CODES
from app.service.score_request import score_request


def list_expired(task: Task) -> list[str]:
    """Names of facts that are out of date today."""
    return [fact.name for fact in task.facts if fact.expires_on and fact.expires_on < task.today]


def list_missing_kinds(task: Task) -> list[str]:
    """Kinds of facts this agent owns but the company has none of."""
    known = {fact.kind for fact in task.facts}
    return [kind for kind in task.fact_kinds if kind not in known]


def rank_contracts(task: Task) -> list[str]:
    """Contract names, biggest amount first."""
    contracts = [fact for fact in task.facts if fact.kind == "CONTRACT" and fact.amount is not None]
    return [fact.name for fact in sorted(contracts, key=lambda fact: fact.amount or 0, reverse=True)]


def score_results(task: Task) -> JsonValue:
    """What the scorer says about each requirement of this agent, by the number the writer sees.

    The scorer is code and the same one the dossier table uses, so the agent and the table never disagree.
    A requirement the backend sent no id for, or did not send to the scorer, has no line.
    """
    if task.score is None:
        return {"scored": False}
    scored = {row.requirement_id: row for row in score_request(task.score).results}
    rows: list[JsonValue] = [
        {"number": number, "status": scored[key].status.value,
         "severity": scored[key].severity.value if scored[key].severity else None,
         "reason": scored[key].reason, "missingDocs": list(scored[key].missing_docs)}
        for number, key in enumerate(task.requirement_ids, 1) if key in scored
    ]
    return {"scored": True, "results": rows}


def cited_law_codes(task: Task) -> dict[str, JsonValue]:
    """The legal documents the requirements name, and today. Nothing of the company or the tender goes out."""
    texts = (text for one in task.requirements for text in (one.name, one.condition, one.quote))
    codes = sorted({citation.code for text in texts for citation in find_law_citations(text)})
    return {"codes": codes[:MAX_CODES], "asOf": task.today.isoformat()}


# In mock mode and when an agent is tried out, the sample stands for the answer of the server.
law_validity = McpTool(
    name="law_validity",
    server=LAWS_SERVER,
    tool=LAW_VALIDITY,
    arguments=cited_law_codes,
    sample={"asOf": "2026-01-01", "laws": [{
        "code": "24/2024/NĐ-CP", "title": "[Mẫu] Nghị định quy định chi tiết Luật Đấu thầu về lựa chọn nhà thầu",
        "status": "IN_FORCE", "validFrom": "2024-02-27", "validTo": None,
    }]},
)
