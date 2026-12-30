"""The loop of one agent, without a run around it."""

from dataclasses import replace
from datetime import date

import pytest
from langgraph.checkpoint.memory import InMemorySaver

from app.agents import tools
from app.agents.sdk import (
    Agent, Task, Team, check_agent, make_team, read_task, reply_task, run_task, start_task,
)
from app.agents.teams.bid_team import AGENTS, finance
from app.core.text import TEXT
from app.drafts.agent import OWNED
from app.model.problem import Problem, ProblemCode
from app.model.run import FailureCode, RunError, RunErrorCode, TaskView, UserReply
from app.requirements.criteria import Group
from app.service import worker
from tests.agents.helpers import RecordingLlm, StubbornLlm, sample, work

NO_CONTRACTS = [fact for fact in sample()["facts"] if fact["kind"] not in ("FINANCE", "CONTRACT")]
LOOP = ["write", "review"]


def team_of(model: RecordingLlm, check_input=lambda *_: [], check_draft=lambda *_: []) -> Team:
    def ask(level, instructions, data, output):
        return model.ask(instructions, data, output)

    return make_team(AGENTS, ask, InMemorySaver(), check_input, check_draft)


def begin(team: Team, **changes) -> TaskView:
    start_task(team, "t", "finance", work(**changes))
    return run_task(team, "t")


def answer(team: Team, action: str, version: int, text: str = "") -> TaskView:
    reply_task(team, "t", UserReply(action=action, version=version, text=text))
    return run_task(team, "t")


@pytest.mark.parametrize("agent", AGENTS, ids=lambda agent: agent.name)
def test_every_agent_runs_without_a_key(agent: Agent) -> None:
    view = check_agent(agent)
    assert (view.status, view.problems) == ("WAITING_USER", [])
    assert view.draft and view.citations


def test_each_group_and_fact_kind_has_exactly_one_agent() -> None:
    groups = [group for agent in AGENTS for group in agent.groups]
    assert sorted(groups) == sorted(Group.__args__)
    assert {agent.section: agent.facts for agent in AGENTS} == OWNED


@pytest.mark.parametrize(("change", "error"), [
    ({"name": "Finance Team"}, ValueError),
    ({"facts": ("PERSONNEL",)}, ValueError),
    ({"prompt": "nowhere.md"}, FileNotFoundError),
])
def test_wrong_declaration_fails_at_once(change: dict, error: type[Exception]) -> None:
    with pytest.raises(error):
        check_agent(replace(finance, **change))


def test_first_draft_is_fixed_once_then_approved() -> None:
    model = RecordingLlm()
    team = team_of(model)
    view = begin(team)
    assert model.calls == LOOP * 2
    assert (view.status, view.version, view.problems) == ("WAITING_USER", 1, [])
    assert answer(team, "APPROVE", 1).status == "DONE"
    assert model.calls == LOOP * 2


def test_agent_only_sees_its_own_part() -> None:
    model = RecordingLlm()
    begin(team_of(model))
    context = model.data[0].context
    assert [requirement.page for requirement in context.requirements] == [20, 22]
    assert {fact.kind for fact in context.capabilities} == {"FINANCE", "CONTRACT"}


def test_reviewer_blockers_allow_two_fixes_then_go_to_the_user() -> None:
    model = StubbornLlm()
    view = begin(team_of(model))
    assert model.calls == LOOP * 3
    assert view.status == "WAITING_USER"
    assert [(problem.code, problem.level) for problem in view.problems] == [("REVIEWER_NOTE", "BLOCKER")]


def test_code_blockers_allow_two_fixes_and_never_reach_the_reviewer() -> None:
    model = RecordingLlm()
    problem = Problem(code=ProblemCode.REQUIREMENT_FORGOTTEN, level="BLOCKER", page=20, detail="Revenue")
    view = begin(team_of(model, check_draft=lambda *_: [problem]))
    assert model.calls == ["write"] * 3
    assert "Revenue" in model.data[1].brief.previous.issues[0].text
    assert [found.code for found in view.problems] == [problem.code]


def test_suggestions_do_not_cause_a_fix() -> None:
    model = RecordingLlm()
    hint = Problem(code=ProblemCode.MISSING_FACT, level="SUGGESTION", detail="x")
    view = begin(team_of(model, check_draft=lambda *_: [hint]))
    assert model.calls == LOOP * 2
    assert [problem.code for problem in view.problems] == ["MISSING_FACT"]


def test_returned_draft_is_rewritten_with_the_note_and_counts_from_zero() -> None:
    model = StubbornLlm()
    team = team_of(model)
    begin(team)
    view = answer(team, "RETURN", 1, "Shorter please")
    assert view.version == 2
    assert model.calls == LOOP * 6
    assert model.data[6].brief.previous.note == "Shorter please"


def test_agent_asks_once_and_uses_the_answer_as_a_fact() -> None:
    model = StubbornLlm()
    team = team_of(model)
    asked = begin(team, facts=NO_CONTRACTS)
    assert model.calls == ["write"]
    assert asked.questions[0].capability_kind == "FINANCE"
    view = answer(team, "ANSWER", 1, "Revenue 3.000.000.000")
    assert view.questions == []
    assert model.data[1].context.capabilities[-1].detail == "Revenue 3.000.000.000"
    assert not model.data[1].brief.can_ask
    assert len(model.calls) == 7 < worker.MAX_CALLS


def test_model_calls_have_a_hard_limit(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setattr(worker, "MAX_FIXES", 99)
    model = StubbornLlm()
    assert begin(team_of(model)).status == "WAITING_USER"
    assert len(model.calls) == 8


@pytest.mark.parametrize(("facts", "reply", "code"), [
    (None, {"action": "APPROVE", "version": 2}, "DRAFT_CHANGED"),
    (None, {"action": "ANSWER", "version": 1, "text": "x"}, "NO_QUESTIONS"),
    (NO_CONTRACTS, {"action": "APPROVE", "version": 1}, "QUESTIONS_OPEN"),
])
def test_replies_that_do_not_fit_are_refused(facts: list | None, reply: dict, code: str) -> None:
    team = team_of(RecordingLlm())
    before = begin(team, **({"facts": facts} if facts else {}))
    with pytest.raises(RunError) as error:
        reply_task(team, "t", UserReply(**reply))
    assert error.value.code == code
    assert read_task(team, "t") == before


def test_bad_input_and_bad_replies_never_reach_the_model() -> None:
    price = Problem(code=ProblemCode.BID_PRICE_FOUND, level="BLOCKER")
    model = RecordingLlm()
    team = team_of(model, check_input=lambda _, notes: [price] if "price" in notes else [])
    with pytest.raises(RunError) as error:
        start_task(team, "other", "finance", work(notes=["price"]))
    assert error.value.code == RunErrorCode.INPUT_REJECTED
    assert model.calls == []
    begin(team)
    with pytest.raises(RunError):
        reply_task(team, "t", UserReply(action="RETURN", version=1, text="price"))


def test_input_hints_stay_visible_next_to_the_draft() -> None:
    hint = Problem(code=ProblemCode.INSTRUCTION_IN_DOCUMENT, level="SUGGESTION", page=20)
    view = begin(team_of(RecordingLlm(), check_input=lambda *_: [hint]))
    assert [problem.code for problem in view.problems] == [hint.code]


def test_tools_read_only_the_task() -> None:
    facts = [
        {"kind": "CONTRACT", "name": "small", "amount": 1, "expiresOn": "2026-01-01"},
        {"kind": "CONTRACT", "name": "big", "amount": 9, "expiresOn": "2026-01-02"},
    ]
    task = Task(tender=sample()["tender"], requirements=(), facts=facts, fact_kinds=("FINANCE", "CONTRACT"),
                today=date(2026, 1, 2))
    assert tools.list_expired(task) == ["small"]
    assert tools.rank_contracts(task) == ["big", "small"]
    assert tools.list_missing_kinds(task) == ["FINANCE"]


@pytest.mark.parametrize("code", [*ProblemCode, *RunErrorCode, *FailureCode])
def test_every_code_has_words(code: str) -> None:
    assert TEXT[code]
