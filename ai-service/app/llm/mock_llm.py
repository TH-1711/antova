"""A model that needs no key. The first draft always gets one blocker, the fixed draft gets none."""

from typing import TypeVar

from pydantic import BaseModel

from app.core.text import text
from app.drafts import mock as mock_drafts
from app.drafts.schemas import AgentOutput, AgentTask, AskingOutput, DraftRequest, PreviousDraft
from app.reviews import mock as mock_reviews
from app.reviews.schemas import ReviewedDraft, ReviewOutput, ReviewRequest, ReviewTask

T = TypeVar("T", bound=BaseModel)


class MockLlm:
    """Fits the Llm protocol, so it can also stand last in a fallback list."""

    def ask(self, instructions: str, data: BaseModel, output: type[T]) -> T:
        if isinstance(data, AgentTask):
            return output.model_validate(_write(data, output).model_dump())
        if isinstance(data, ReviewTask):
            return output.model_validate(_review(data).model_dump())
        raise TypeError(f"The mock model has no reply for {type(data).__name__}")


def _write(task: AgentTask, output: type[BaseModel]) -> AgentOutput:
    brief = task.brief
    if brief.previous and not brief.previous.note:
        # The mock writes the note into the draft. Without one it writes a count, a number with no source.
        previous = PreviousDraft(**brief.previous.model_dump() | {"note": text("MOCK_NOTE")})
        brief = brief.model_copy(update={"previous": previous})
    draft = mock_drafts.draft_with_brief(DraftRequest(kind=task.kind, context=task.context, brief=brief), brief)
    used = [requirement.number for requirement in task.context.requirements]
    if output is AskingOutput:
        return AskingOutput(content=draft.content, used_requirements=used, missing=draft.missing)
    return AgentOutput(content=draft.content, used_requirements=used)


def _review(task: ReviewTask) -> ReviewOutput:
    draft = ReviewedDraft(content=task.draft)
    return ReviewOutput(issues=mock_reviews.find(ReviewRequest(kind=task.kind, context=task.context, draft=draft)))
