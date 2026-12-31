import time

from app.answers import mock
from app.answers.rewriting import search_terms
from app.answers.schemas import AnswerOutput, AnswerRequest, AnswerResult
from app.embedding.retrieve import LABEL, Retrieval, labelled_pages, quotable_parts
from app.embedding.search import ClauseSearch, find_clauses
from app.embedding.store import IndexStore, Trace, record
from app.embedding.trace import cited_ids, explain
from app.errors import ModelError
from app.etl.grounding import as_pages, require_grounded
from app.etl.relevance import fits, pick_pages
from app.etl.tidy import tidy_pages
from app.llm.client import Llm
from app.shared import Citation, Page

# Marks sample data, see app/requirements/mock.py.
SAMPLE = "[Mẫu]"

# Khoảng 10 trang HSMT. Cả bộ dài gấp nhiều lần giới hạn của mô hình và tốn token cho mỗi câu hỏi.
MAX_PAGES_CHARS = 24_000

INSTRUCTIONS = (
    "Trả lời question dựa trên pages (các trang HSMT liên quan nhất, có thể không phải toàn bộ) và context "
    "(yêu cầu đã trích, năng lực công ty). "
    "Dưới 200 từ, không dùng Markdown. citations chép nguyên văn câu làm căn cứ và số trang, lấy từ pages "
    "hoặc requirements. Câu chào hay câu không hỏi về hồ sơ thì đặt found là false và trả lời ngắn gọn. "
    "Không có căn cứ nào thì đặt found là false, citations rỗng, nói là "
    "chưa tìm thấy trong các trang đã đọc, không kết luận HSMT không có, và nói cần thêm tài liệu gì."
)
# Added for the clause search only, where each clause comes under a line that names it.
CLAUSE_NOTE = (
    f" Dòng bắt đầu bằng {LABEL.strip()} là tên điều khoản do hệ thống thêm, không chép vào quote."
    " Dòng E-CDNT của Bảng dữ liệu đấu thầu (E-BDL) ghi giá trị riêng của gói thầu này cho Mục cùng số ở Chương I:"
    " Mục nào nói theo quy định tại E-BDL thì trả lời bằng dòng E-CDNT đó và dẫn cả dòng đó."
    " Chỗ ghi Hệ thống trích xuất từ E-TBMT hoặc để trống nghĩa là giá trị nằm ở thông báo mời thầu, không nằm"
    " trong HSMT: khi đó found vẫn là true, nói rõ điều đó, dẫn dòng ấy, và trả lời phần còn lại của câu hỏi."
)


def answer(
    request: AnswerRequest, llm: Llm | None, rewriter: Llm | None = None, search: ClauseSearch | None = None,
) -> AnswerResult:
    """search chooses the clause search, None the page search. rewriter rewords the question before searching."""
    if llm is None:
        return _sample(request, search)
    request = _without_samples(request)
    if search is not None:
        return _answer_by_clause(request, llm, rewriter, search)
    pages = _relevant_pages(request, rewriter)
    output = llm.ask(INSTRUCTIONS, request.model_copy(update={"pages": pages}), AnswerOutput)
    if not output.found:
        return AnswerResult(mode="API", found=False, answer=output.answer, citations=[])
    if not output.citations:
        raise ModelError("AI trả lời mà không dẫn nguồn. Vui lòng hỏi lại.")
    require_grounded(output.citations, pages + as_pages(request.context.requirements))
    return AnswerResult(mode="API", found=True, answer=output.answer, citations=output.citations)


def _sample(request: AnswerRequest, search: ClauseSearch | None) -> AnswerResult:
    """The sample answer. Its explanation is real: the search needs no model, so it runs in mock mode too."""
    result = mock.answer(request)
    if search is None or not request.pages:
        return result
    found = _search(request, None, search)
    return result.model_copy(update={"explanation": explain(found, result.citations)})


def _answer_by_clause(request: AnswerRequest, llm: Llm, rewriter: Llm | None, search: ClauseSearch) -> AnswerResult:
    """Searches clauses and follows their references. A quote must come from one of the clauses that were sent."""
    started = time.monotonic()
    found = _search(request, rewriter, search)
    seconds = time.monotonic() - started
    sent = request.model_copy(update={"pages": labelled_pages(found), "company_id": None, "tender_id": None})
    output = llm.ask(INSTRUCTIONS + CLAUSE_NOTE, sent, AnswerOutput)
    citations = output.citations if output.found else []
    if output.found and not citations:
        raise ModelError("AI trả lời mà không dẫn nguồn. Vui lòng hỏi lại.")
    require_grounded(citations, quotable_parts(found) + as_pages(request.context.requirements))
    # Without a quote the explanation still says how much was searched, so "not found" is not read as "not there".
    explanation = explain(found, citations, output.answer if output.found else "")
    _record(request, search.index, found, citations, explanation.flags, seconds)
    return AnswerResult(
        mode="API", found=output.found, answer=output.answer, citations=citations, explanation=explanation,
    )


def _search(request: AnswerRequest, rewriter: Llm | None, search: ClauseSearch) -> Retrieval:
    owner = (request.company_id, request.tender_id) if request.company_id and request.tender_id else None
    return find_clauses(
        search, request.question, request.pages, owner, MAX_PAGES_CHARS,
        reword=lambda: search_terms(request.question, rewriter),
    )


def _record(
    request: AnswerRequest, index: IndexStore, found: Retrieval, citations: list[Citation], flags: list[str],
    seconds: float,
) -> None:
    """Keys and flags only. Kept when the backend said whose tender this is."""
    if request.company_id is None or request.tender_id is None:
        return
    record(index, Trace(
        company_id=request.company_id, tender_id=request.tender_id, feature="ANSWER", mode="API",
        clauses_searched=len(found.graph.clauses), sent=tuple(hit.clause.id for hit in found.hits),
        cited=tuple(cited_ids(found, citations)), flags=tuple(flags), seconds=round(seconds, 3),
    ))


def _without_samples(request: AnswerRequest) -> AnswerRequest:
    """A real answer must not cite requirements that an earlier mock run made up."""
    real = [one for one in request.context.requirements if not one.name.startswith(SAMPLE)]
    return request.model_copy(update={"context": request.context.model_copy(update={"requirements": real})})


def _relevant_pages(request: AnswerRequest, rewriter: Llm | None) -> list[Page]:
    pages = tidy_pages(request.pages)
    if fits(pages, MAX_PAGES_CHARS):
        return pages
    return pick_pages(request.question, pages, MAX_PAGES_CHARS, search_terms(request.question, rewriter))
