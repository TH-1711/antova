"""What an agent is, and what its tools may see."""

from collections.abc import Callable
from dataclasses import dataclass
from datetime import date
from typing import Literal, Protocol, TypeVar

from pydantic import BaseModel, ConfigDict, JsonValue

from app.drafts.schemas import CapabilityKind
from app.requirements.criteria import Group
from app.shared import Capability, DraftKind, SourcedRequirement, Tender

T = TypeVar("T", bound=BaseModel)
Level = Literal["fast", "smart"]


class Ask(Protocol):
    """One model call. Same as Llm.ask, plus the level that picks the model."""

    def __call__(self, level: Level, instructions: str, data: BaseModel, output: type[T]) -> T: ...


class Task(BaseModel):
    """What a tool sees. Read only, and already limited to what the agent owns."""

    model_config = ConfigDict(frozen=True)

    tender: Tender
    requirements: tuple[SourcedRequirement, ...]
    facts: tuple[Capability, ...]
    fact_kinds: tuple[CapabilityKind, ...]
    today: date


@dataclass(frozen=True)
class Agent:
    """One department. Code runs every tool before the agent writes; the model never picks a tool."""

    name: str
    section: DraftKind
    prompt: str
    level: Level
    groups: tuple[Group, ...]
    facts: tuple[CapabilityKind, ...]
    tools: tuple[Callable[[Task], JsonValue], ...] = ()
