"""What a task says it needs from the user: interaction, the replies it offers, and the step it is at."""

from threading import Event

import pytest

from app.errors import ModelTimeout
from app.model.problem import Problem
from app.model.run import FailureCode, Interaction, ReplyAction, RunError, TaskStatus, TaskView, UserReply, offered
from tests.agents.helpers import RecordingLlm, request, wait_idle

NONE, ANSWER, DECISION = Interaction.NONE, Interaction.ANSWER, Interaction.DECISION
APPROVE, RETURN, REPLY, RETRY = ReplyAction.APPROVE, ReplyAction.RETURN, ReplyAction.ANSWER, ReplyAction.RETRY


@pytest.mark.parametrize(("status", "questions", "error", "price", "interaction", "actions"), [
    (TaskStatus.RUNNING, False, None, False, NONE, []),
    (TaskStatus.WAITING_USER, True, None, False, ANSWER, [REPLY, RETURN]),
    (TaskStatus.WAITING_USER, False, None, False, DECISION, [APPROVE, RETURN]),
    # A draft that shows the bid price is never approved, so approving is not offered.
    (TaskStatus.WAITING_USER, False, None, True, DECISION, [RETURN]),
    (TaskStatus.FAILED, False, FailureCode.MODEL_TIMEOUT, False, DECISION, [RETRY]),
    (TaskStatus.FAILED, False, FailureCode.MODEL_ERROR, False, DECISION, [RETRY]),
    (TaskStatus.FAILED, False, FailureCode.INTERNAL_ERROR, False, DECISION, [RETRY]),
    # Nothing the user can send from here makes these go on.
    (TaskStatus.FAILED, False, FailureCode.WORK_LOST, False, NONE, []),
    (TaskStatus.FAILED, False, FailureCode.MODE_CHANGED, False, NONE, []),
    (TaskStatus.FAILED, False, FailureCode.BID_CLOSED, False, NONE, []),
    (TaskStatus.DONE, False, None, False, NONE, []),
])
def test_what_is_offered_follows_from_the_state(status, questions, error, price, interaction, actions) -> None:
    assert offered(status, questions, error, price) == (interaction, actions)


def test_a_view_says_it_from_what_it_holds_and_a_changed_copy_says_the_new_thing() -> None:
    waiting = TaskView(agent="finance", section="CAPABILITY", status="WAITING_USER", version=1, draft="x")
    priced = waiting.model_copy(update={"problems": [Problem(code="BID_PRICE_FOUND", level="BLOCKER")]})
    hinted = waiting.model_copy(update={"problems": [Problem(code="BID_PRICE_FOUND", level="SUGGESTION")]})

    assert (waiting.interaction, waiting.actions) == (DECISION, [APPROVE, RETURN])
    assert priced.actions == [RETURN] and hinted.actions == [APPROVE, RETURN]
    assert waiting.model_copy(update={"status": TaskStatus.RUNNING}).interaction == NONE
    sent = waiting.model_dump(mode="json", by_alias=True)
    assert (sent["interaction"], sent["actions"], sent["step"]) == ("DECISION", ["APPROVE", "RETURN"], None)


@pytest.mark.parametrize("mode", ["MOCK", "API"])
def test_a_draft_waits_for_a_decision_and_an_approved_one_waits_for_nothing(open_service, mode: str) -> None:
    service, wanted = open_service(RecordingLlm(), mode), request("finance", "legal")
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)

    assert [(task.interaction, task.actions, task.step) for task in run.tasks] == [(DECISION, [APPROVE, RETURN], None)] * 2
    assert run.interaction == DECISION
    for agent in ("finance", "legal"):
        service.reply(run.id, wanted.company_id, agent, UserReply(action="APPROVE", version=1))
    done = wait_idle(service, run.id, wanted.company_id)
    assert [(task.status, task.interaction, task.actions) for task in done.tasks] == [("DONE", NONE, [])] * 2
    assert done.interaction == NONE


def test_open_questions_wait_for_an_answer_and_what_is_not_offered_is_refused(open_service) -> None:
    service, wanted = open_service(RecordingLlm()), request("finance", facts=[])
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)
    task = run.tasks[0]

    assert task.questions and (task.interaction, task.actions) == (ANSWER, [REPLY, RETURN])
    assert run.interaction == ANSWER
    for action in set(ReplyAction) - set(task.actions):
        with pytest.raises(RunError):
            service.reply(run.id, wanted.company_id, "finance", UserReply(action=action, version=1))
    service.reply(run.id, wanted.company_id, "finance", UserReply(action="ANSWER", version=1, text="Có"))
    answered = wait_idle(service, run.id, wanted.company_id).tasks[0]
    assert (answered.interaction, answered.actions) == (DECISION, [APPROVE, RETURN])
    with pytest.raises(RunError, match="NO_QUESTIONS"):
        service.reply(run.id, wanted.company_id, "finance", UserReply(action="ANSWER", version=answered.version, text="x"))


def test_a_failed_task_offers_a_retry_and_the_run_asks_for_the_highest_need(open_service) -> None:
    def fail_legal(_, data) -> None:
        if data.kind == "COVER_LETTER":
            raise ModelTimeout("slow")

    service, wanted = open_service(RecordingLlm(fail_legal)), request("finance", "legal", facts=[])
    run = wait_idle(service, service.start_run(wanted).id, wanted.company_id)
    tasks = {task.agent: task for task in run.tasks}

    assert (tasks["legal"].status, tasks["legal"].interaction, tasks["legal"].actions) == ("FAILED", DECISION, [RETRY])
    assert tasks["finance"].interaction == ANSWER
    # One agent needs an answer, another a decision: the run shows the higher one.
    assert run.interaction == DECISION


def test_a_working_task_waits_for_nothing_and_names_its_step(open_service) -> None:
    release, writing = Event(), Event()

    def hold(kind, _) -> None:
        writing.set()
        release.wait(5)

    service, wanted = open_service(RecordingLlm(hold)), request("finance")
    run = service.start_run(wanted)
    try:
        assert writing.wait(5)
        task = service.get_run(run.id, wanted.company_id).tasks[0]
        assert (task.status, task.interaction, task.actions, task.step) == ("RUNNING", NONE, [], "WRITE")
        assert task.draft is None
    finally:
        release.set()
    waiting = wait_idle(service, run.id, wanted.company_id).tasks[0]
    assert (waiting.status, waiting.step) == ("WAITING_USER", None)
