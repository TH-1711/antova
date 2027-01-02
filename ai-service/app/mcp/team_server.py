"""The MCP server "team": an agent of this service answers a question about the data it owns.

Other agents reach it through the gateway, so an answer passes the same limits and filters as any tool result.
The server keeps nothing: the facts come with the question.
"""

from collections.abc import Mapping, Sequence
from pathlib import Path

from pydantic import Field, JsonValue, ValidationError

from app.agents.agent import Agent, Ask
from app.agents.consult import MAX_FACTS, ConsultOutput, ConsultTask, grounded
from app.mcp.server import BadArguments, ServedTool, ToolServer
from app.shared import ApiModel, Capability

TEAM_SERVER = "team"
ASK_DEPARTMENT = "ask_department"
PROMPTS = Path(__file__).resolve().parents[1] / "prompts" / "agents"


class DepartmentQuestion(ApiModel):
    """to is the agent that owns the data. facts are its data of that kind, as the run holds them."""

    to: str = Field(min_length=1, max_length=40)
    kind: str = Field(min_length=1, max_length=40)
    question: str = Field(min_length=1, max_length=500)
    facts: list[Capability] = Field(max_length=MAX_FACTS)


class DepartmentAnswer(ApiModel):
    """found is false when the agent has no such data, or when its answer did not rest on its data."""

    found: bool
    answer: str
    used: list[str]


NOTHING = DepartmentAnswer(found=False, answer="", used=[])


def team_server(agents: Sequence[Agent], ask: Ask) -> ToolServer:
    """ask is one model call, as the agents themselves use it."""
    by_name = {agent.name: agent for agent in agents}
    guide = (PROMPTS / "_consult.md").read_text(encoding="utf-8").strip()
    prompts = {agent.name: (PROMPTS / agent.prompt).read_text(encoding="utf-8").strip() for agent in agents}

    def run(arguments: Mapping[str, JsonValue]) -> Mapping[str, JsonValue]:
        try:
            asked = DepartmentQuestion.model_validate(arguments)
        except ValidationError as error:
            places = "; ".join(f"{'.'.join(map(str, one['loc']))}: {one['type']}" for one in error.errors())
            raise BadArguments(f"Invalid arguments: {places}") from None
        agent = by_name.get(asked.to)
        if agent is None or asked.kind not in agent.facts:
            raise BadArguments("This department does not own that kind of data")
        facts = [fact for fact in asked.facts if fact.kind == asked.kind]
        task = ConsultTask(kind=asked.kind, question=asked.question, facts=facts)
        output = ask(agent.level, f"{prompts[agent.name]}\n\n{guide}", task, ConsultOutput)
        found = grounded(output, facts)
        # An answer that does not rest on the facts is no answer: nothing of it is passed on.
        answer = DepartmentAnswer(found=True, answer=output.answer, used=output.used_facts) if found else NOTHING
        return answer.model_dump(mode="json", by_alias=True)

    tool = ServedTool(
        name=ASK_DEPARTMENT,
        description=(
            "Ask the department that owns a kind of company data (finance, technical, people, legal) a question. "
            "It answers only from the facts given with the question, or says it has none."
        ),
        input_schema=DepartmentQuestion.model_json_schema(by_alias=True),
        output_schema=DepartmentAnswer.model_json_schema(by_alias=True),
        run=run,
    )
    return ToolServer(TEAM_SERVER, [tool])
