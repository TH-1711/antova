"""One agent asks another for data it does not own. The agent that owns the data answers with a model call,
and code decides whether the answer may be passed on.

The asker never reads the other department's data, only the answer. The asked agent cannot ask anybody in turn.
"""

import re
from collections.abc import Mapping, Sequence
from typing import Annotated, ClassVar

from pydantic import Field

from app.agents.agent import Agent
from app.core.labels import Label, Purpose
from app.drafts.schemas import MissingInfo
from app.service.bid_price import mentions_bid_price
from app.shared import ApiModel, Capability

# For one draft. Each question costs a model call of the asked agent and a rewrite of the asker.
MAX_CONSULTS = 3
MAX_FACTS = 30
_DIGITS = re.compile(r"\d+(?:[.,\s]\d+)*")


class ConsultTask(ApiModel):
    """What the asked agent gets: the question of a colleague and its own data of that kind."""

    sent_for: ClassVar[Purpose | None] = Purpose.ASK_COLLEAGUE

    kind: Annotated[str, Label.COMPANY]
    question: Annotated[str, Label.COMPANY]
    facts: list[Capability]


class ConsultOutput(ApiModel):
    """used_facts are the names of the facts the answer rests on."""

    found: bool
    answer: str = Field(default="", max_length=1000)
    used_facts: list[str] = []


def owner_of(agents: Mapping[str, Agent], asker: str, kind: str) -> str | None:
    """The agent that owns this kind of data, when it is not the asker itself."""
    return next((agent.name for agent in agents.values() if kind in agent.facts and agent.name != asker), None)


def other_kinds(agents: Mapping[str, Agent], asker: str) -> list[str]:
    """Kinds of data this agent may ask a colleague about."""
    return sorted({kind for agent in agents.values() if agent.name != asker for kind in agent.facts})


def foreign_needs(agents: Mapping[str, Agent], asker: str, asked: Sequence[MissingInfo]) -> list[MissingInfo]:
    """What the writer lacks that a colleague owns: one question for each kind, never about the bid price."""
    needs: dict[str, MissingInfo] = {}
    for item in asked:
        if owner_of(agents, asker, item.capability_kind) and not mentions_bid_price(item.question):
            needs.setdefault(item.capability_kind, item)
    return list(needs.values())[:MAX_CONSULTS]


def grounded(output: ConsultOutput, facts: Sequence[Capability]) -> bool:
    """True when the answer rests on what the asked agent was given: every figure in it is a figure of its facts,
    and every fact it names exists. An answer that fails here is treated as no answer."""
    if not output.found or not output.answer.strip():
        return False
    if not set(output.used_facts) <= {fact.name for fact in facts}:
        return False
    known = {number for fact in facts for number in figures(f"{fact.name} {fact.detail} {fact.amount or ''}")}
    return figures(output.answer) <= known


def figures(text: str) -> set[str]:
    """Figures as bare digits, so 1.200.000.000 and 1200000000 are the same figure."""
    return {re.sub(r"\D", "", found) for found in _DIGITS.findall(text)}
