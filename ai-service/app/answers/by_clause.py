"""TovaBot searching clause by clause: what is sent, what may be quoted, when to ask again, what is explained."""

import logging
import time
from collections.abc import Sequence
from datetime import date, datetime, timedelta, timezone

from app.answers.instructions import CASE_NOTE, CLAUSE_NOTE, INSTRUCTIONS, MAX_PAGES_CHARS
from app.answers.rewriting import search_terms
from app.answers.schemas import AnswerRequest, AnswerResult, ClauseAnswerOutput
from app.embedding.experience import PickedCase, asks_for_experience, pick_cases
from app.embedding.retrieve import Retrieval, labelled_pages, quotable_parts
from app.embedding.search import ClauseSearch, find_clauses
from app.embedding.laws import cited_laws, law_codes
from app.embedding.store import Trace, known_laws, record
from app.embedding.trace import (
    CaseRead, Experience, Explanation, cited_clauses, cited_ids, explain, skipped_rows,
)
from app.errors import AiError, ModelError
from app.etl.clauses import Clause
from app.etl.evidence import normalize
from app.etl.grounding import as_pages, require_grounded
from app.llm.client import Llm
from app.llm.fallback import with_fallback
from app.shared import Citation

LOG = logging.getLogger(__name__)
# A second question to the model only when the first one left this much of the 60 seconds the backend waits.
ASK_AGAIN_WITHIN = 20.0
# Search, first answer and second answer together end by this, so the backend never gives up on a good answer.
# The rest of its 60 seconds is for what comes after the model: reading laws and saving the trace.
ANSWER_SECONDS = 50.0
# A law starts and ends by the calendar of Vietnam, which has no summer time.
VIETNAM = timezone(timedelta(hours=7))


def answer_by_clause(request: AnswerRequest, llm: Llm, rewriter: Llm | None, search: ClauseSearch) -> AnswerResult:
    """Searches clauses and follows their references. A quote must come from one of the clauses that were sent."""
    started = time.monotonic()
    found = _search(request, rewriter, search)
    seconds = time.monotonic() - started
    cases = pick_cases(request.question, request.loss_cases) if asks_for_experience(request.question) else None
    sent = request.model_copy(update={
        "pages": labelled_pages(found), "loss_cases": [picked.case for picked in cases or []],
    })
    instructions = INSTRUCTIONS + CLAUSE_NOTE + (CASE_NOTE if cases else "")
    in_time = with_fallback([llm], ANSWER_SECONDS - (time.monotonic() - started))
    output = _ask(in_time, instructions, sent, found, cases)
    again = _ask_again(llm, instructions, sent, found, cases, output, time.monotonic() - started)
    output = again or output
    citations = output.citations if output.found else []
    explanation = _explain(request, found, cases, output, asked_again=again is not None)
    explanation = _with_laws(explanation, found, citations, search)
    _record(request, search, found, citations, explanation.flags, seconds)
    return AnswerResult(
        mode="API", found=output.found, answer=output.answer, citations=citations, explanation=explanation,
        case_ids=output.case_ids,
    )


def sample_with_explanation(request: AnswerRequest, sample: AnswerResult, search: ClauseSearch | None) -> AnswerResult:
    """The sample answer. Its explanation is real: the search needs no model, so it runs in mock mode too."""
    if search is None or not request.pages:
        return sample
    return sample.model_copy(update={"explanation": explain(_search(request, None, search), sample.citations)})


def _search(request: AnswerRequest, rewriter: Llm | None, search: ClauseSearch) -> Retrieval:
    owner = (request.company_id, request.tender_id) if request.company_id and request.tender_id else None
    return find_clauses(
        search, request.question, request.pages, owner, MAX_PAGES_CHARS,
        reword=lambda: search_terms(request.question, rewriter),
    )


def _ask(
    llm: Llm, instructions: str, sent: AnswerRequest, found: Retrieval, cases: Sequence[PickedCase] | None,
) -> ClauseAnswerOutput:
    """One answer of the model, refused unless every quote and every old case it names was really sent."""
    output = llm.ask(instructions, sent, ClauseAnswerOutput)
    if not output.found:
        return output.model_copy(update={"citations": [], "case_ids": []})
    if not cases:
        # No case was sent, so whatever the model wrote there is not a source and is not held against the answer.
        output = output.model_copy(update={"case_ids": []})
    known = {picked.case.id for picked in cases or []}
    if any(case_id not in known for case_id in output.case_ids):
        raise ModelError("AI dẫn một ca trượt không có trong danh sách. Vui lòng hỏi lại.")
    if not output.citations and not output.case_ids:
        raise ModelError("AI trả lời mà không dẫn nguồn. Vui lòng hỏi lại.")
    require_grounded(output.citations, quotable_parts(found) + as_pages(sent.context.requirements))
    return output


def _ask_again(
    llm: Llm, instructions: str, sent: AnswerRequest, found: Retrieval, cases: Sequence[PickedCase] | None,
    first: ClauseAnswerOutput, elapsed: float,
) -> ClauseAnswerOutput | None:
    """A second answer when the first quoted an instruction and passed over its data sheet row, which it was sent.

    None when there was no need or no time, or when the second answer is not better: the first one then stands.
    The second call gets only the time that is left, and a late answer is dropped.
    """
    skipped = _skipped(found, first)
    if not skipped or elapsed > ASK_AGAIN_WITHIN:
        return None
    rows = ", ".join(f"dòng {row.number} cho Mục {rule.number}" for rule, row in skipped)
    note = (
        f" Câu trả lời trước dẫn Mục của Chương I mà bỏ qua giá trị riêng của gói thầu ở {rows}."
        " Đọc lại các dòng đó, trả lời theo giá trị của gói thầu này và dẫn cả dòng đó."
    )
    try:
        second = _ask(with_fallback([llm], ANSWER_SECONDS - elapsed), instructions + note, sent, found, cases)
    except AiError as error:
        LOG.warning("The second answer failed, the first one stands: %s", type(error).__name__)
        return None
    return second if _is_better(found, first, second, skipped) else None


def _skipped(found: Retrieval, output: ClauseAnswerOutput) -> list[tuple[Clause, Clause]]:
    """The instructions the answer quotes whose data sheet row was sent and is not quoted."""
    was_sent = {hit.clause.id for hit in found.hits}
    return [(rule, row) for rule, row in skipped_rows(found, output.citations) if row.id in was_sent]


def _is_better(
    found: Retrieval, first: ClauseAnswerOutput, second: ClauseAnswerOutput, skipped: list[tuple[Clause, Clause]],
) -> bool:
    """Quotes a row the first passed over, passes over fewer rows, and keeps every old case the first rested on."""
    if not second.found or not set(first.case_ids) <= set(second.case_ids):
        return False
    quoted = set(cited_ids(found, second.citations))
    return any(row.id in quoted for _, row in skipped) and len(_skipped(found, second)) < len(skipped)


def _explain(
    request: AnswerRequest, found: Retrieval, cases: Sequence[PickedCase] | None, output: ClauseAnswerOutput,
    asked_again: bool,
) -> Explanation:
    """Without a quote the explanation still says how much was searched, so "not found" is not read as "not there"."""
    # Only the cases the answer names: a number from a case it did not use is still a number without a source.
    used = [picked.case for picked in cases or [] if picked.case.id in output.case_ids]
    texts = [f"{case.reason} {case.lesson}" for case in used]
    explanation = explain(found, output.citations, output.answer if output.found else "", texts)
    flags = [*explanation.flags, *(["ASKED_AGAIN"] if asked_again else [])]
    experience = None
    if cases is not None:
        category = normalize(request.context.tender.category)
        experience = Experience(cases_searched=len(request.loss_cases), cases=[
            CaseRead(
                id=picked.case.id, title=picked.case.title, category=picked.case.category,
                same_category=normalize(picked.case.category) == category, found_by=picked.found_by,
                used=picked.case.id in output.case_ids,
            )
            for picked in cases
        ])
    return explanation.model_copy(update={"flags": flags, "experience": experience})


def _with_laws(
    explanation: Explanation, found: Retrieval, citations: Sequence[Citation], search: ClauseSearch,
) -> Explanation:
    """Adds the legal documents the quoted clauses name, and a flag when one is not in force today."""
    clauses = cited_clauses(found, citations)
    today = _today()
    laws = cited_laws(clauses, known_laws(search.index, law_codes(clauses), today), today)
    if not laws:
        return explanation
    lapsed = ["LAW_NOT_IN_FORCE"] if any(law.status == "NOT_IN_FORCE" for law in laws) else []
    return explanation.model_copy(update={"laws": laws, "flags": [*explanation.flags, *lapsed]})


def _today() -> date:
    return datetime.now(VIETNAM).date()


def _record(
    request: AnswerRequest, search: ClauseSearch, found: Retrieval, citations: list[Citation], flags: Sequence[str],
    seconds: float,
) -> None:
    """Keys and flags only. Kept when the backend said whose tender this is."""
    if request.company_id is None or request.tender_id is None:
        return
    record(search.index, Trace(
        company_id=request.company_id, tender_id=request.tender_id, feature="ANSWER", mode="API",
        clauses_searched=len(found.graph.clauses), sent=tuple(hit.clause.id for hit in found.hits),
        cited=tuple(cited_ids(found, citations)), flags=tuple(flags), seconds=round(seconds, 3),
    ))
