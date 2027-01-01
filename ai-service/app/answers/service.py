from app.answers import mock
from app.answers.by_clause import answer_by_clause, sample_with_explanation
from app.answers.instructions import INSTRUCTIONS, MAX_PAGES_CHARS
from app.answers.rewriting import search_terms
from app.answers.schemas import AnswerOutput, AnswerRequest, AnswerResult
from app.embedding.search import ClauseSearch
from app.errors import ModelError
from app.etl.grounding import as_pages, require_grounded
from app.etl.relevance import fits, pick_pages
from app.etl.tidy import tidy_pages
from app.llm.client import Llm
from app.shared import Page

# Marks sample data, see app/requirements/mock.py.
SAMPLE = "[Mẫu]"


def answer(
    request: AnswerRequest, llm: Llm | None, rewriter: Llm | None = None, search: ClauseSearch | None = None,
) -> AnswerResult:
    """search chooses the clause search, None the page search. rewriter rewords the question before searching."""
    if llm is None:
        return sample_with_explanation(request, mock.answer(request), search)
    request = _without_samples(request)
    if search is not None:
        return answer_by_clause(request, llm, rewriter, search)
    pages = _relevant_pages(request, rewriter)
    # The old cases are for the clause search. Here the model reads what it always read.
    output = llm.ask(INSTRUCTIONS, request.model_copy(update={"pages": pages, "loss_cases": []}), AnswerOutput)
    if not output.found:
        return AnswerResult(mode="API", found=False, answer=output.answer, citations=[])
    if not output.citations:
        raise ModelError("AI trả lời mà không dẫn nguồn. Vui lòng hỏi lại.")
    require_grounded(output.citations, pages + as_pages(request.context.requirements))
    return AnswerResult(mode="API", found=True, answer=output.answer, citations=output.citations)


def _without_samples(request: AnswerRequest) -> AnswerRequest:
    """A real answer must not cite requirements that an earlier mock run made up."""
    real = [one for one in request.context.requirements if not one.name.startswith(SAMPLE)]
    return request.model_copy(update={"context": request.context.model_copy(update={"requirements": real})})


def _relevant_pages(request: AnswerRequest, rewriter: Llm | None) -> list[Page]:
    pages = tidy_pages(request.pages)
    if fits(pages, MAX_PAGES_CHARS):
        return pages
    return pick_pages(request.question, pages, MAX_PAGES_CHARS, search_terms(request.question, rewriter))
