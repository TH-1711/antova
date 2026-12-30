"""Tools are plain functions: read a Task, return JSON."""

from app.agents.agent import Task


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
