"""What an agent is, and what its tools may see."""

from collections.abc import Callable, Mapping
from dataclasses import dataclass
from datetime import date
from typing import Literal, Protocol, TypeVar

from pydantic import BaseModel, ConfigDict, JsonValue

from app.drafts.schemas import CapabilityKind
from app.model.score import ScoreRequest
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
    # The id of each requirement, in the same order, and the scoring input of the whole bid when there is one.
    requirement_ids: tuple[str | None, ...] = ()
    score: ScoreRequest | None = None


@dataclass(frozen=True)
class McpTool:
    """A tool of an MCP server, attached to an agent. It is called through the gateway, see app/mcp.

    arguments builds what is sent from the Task, so code decides what leaves this service, never the model.
    sample is what the tool gives in mock mode and when an agent is tried out: nothing leaves then.
    """

    name: str
    server: str
    tool: str
    arguments: Callable[[Task], Mapping[str, JsonValue]]
    sample: JsonValue


class RemoteTools(Protocol):
    """The gateway as an agent team sees it."""

    def attach(self, agent: str, server: str, tool: str) -> None: ...

    def call(
        self, agent: str, server: str, tool: str, arguments: Mapping[str, JsonValue], seconds: float = ...,
    ) -> JsonValue: ...


Tool = Callable[[Task], JsonValue] | McpTool


def tool_name(tool: Tool) -> str:
    """The key of its result among what the writer is given."""
    return tool.name if isinstance(tool, McpTool) else tool.__name__


@dataclass(frozen=True)
class Agent:
    """One department. Code runs every tool before the agent writes; the model never picks a tool."""

    name: str
    section: DraftKind
    prompt: str
    level: Level
    groups: tuple[Group, ...]
    facts: tuple[CapabilityKind, ...]
    tools: tuple[Tool, ...] = ()
