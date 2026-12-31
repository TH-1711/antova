from app.answers import mock
from app.answers.rewriting import search_terms
from app.answers.schemas import AnswerOutput, AnswerRequest, AnswerResult
from app.embedding.graph import build_graph
from app.embedding.retrieve import LABEL, labelled_pages, quotable_parts, retrieve, sends_whole
from app.embedding.trace import explain
from app.errors import ModelError
from app.etl.grounding import as_pages, require_grounded
from app.etl.relevance import fits, pick_pages
from app.etl.tidy import tidy_pages
from app.llm.client import Llm
from app.shared import Page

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
    request: AnswerRequest, llm: Llm | None, rewriter: Llm | None = None, by_clause: bool = False,
) -> AnswerResult:
    """rewriter viết lại câu hỏi trước khi tìm trang. Không có hoặc bị lỗi thì tìm bằng câu hỏi gốc."""
    if llm is None:
        return mock.answer(request)
    request = _without_samples(request)
    if by_clause:
        return _answer_by_clause(request, llm, rewriter)
    pages = _relevant_pages(request, rewriter)
    output = llm.ask(INSTRUCTIONS, request.model_copy(update={"pages": pages}), AnswerOutput)
    if not output.found:
        return AnswerResult(mode="API", found=False, answer=output.answer, citations=[])
    if not output.citations:
        raise ModelError("AI trả lời mà không dẫn nguồn. Vui lòng hỏi lại.")
    require_grounded(output.citations, pages + as_pages(request.context.requirements))
    return AnswerResult(mode="API", found=True, answer=output.answer, citations=output.citations)


def _answer_by_clause(request: AnswerRequest, llm: Llm, rewriter: Llm | None) -> AnswerResult:
    """Searches clauses and follows their references. A quote must come from one of the clauses that were sent."""
    graph = build_graph(_clean(request.pages))
    # Asked with the same measure the search uses, so a search never runs without the rewording.
    terms = "" if sends_whole(graph, MAX_PAGES_CHARS) else search_terms(request.question, rewriter)
    found = retrieve(request.question, graph, MAX_PAGES_CHARS, terms)
    sent = request.model_copy(update={"pages": labelled_pages(found)})
    output = llm.ask(INSTRUCTIONS + CLAUSE_NOTE, sent, AnswerOutput)
    if not output.found:
        # The explanation still says how much was searched, so "not found" is not read as "not in the tender".
        return AnswerResult(
            mode="API", found=False, answer=output.answer, citations=[], explanation=explain(found, []),
        )
    if not output.citations:
        raise ModelError("AI trả lời mà không dẫn nguồn. Vui lòng hỏi lại.")
    require_grounded(output.citations, quotable_parts(found) + as_pages(request.context.requirements))
    explanation = explain(found, output.citations, output.answer)
    return AnswerResult(
        mode="API", found=True, answer=output.answer, citations=output.citations, explanation=explanation,
    )


def _clean(pages: list[Page]) -> list[Page]:
    """tidy_pages drops the scan mark, which the explanation needs."""
    return [
        Page(page=page.page, text=tidy.text, scanned=page.scanned)
        for page, tidy in zip(pages, tidy_pages(pages), strict=True)
    ]


def _without_samples(request: AnswerRequest) -> AnswerRequest:
    """A real answer must not cite requirements that an earlier mock run made up."""
    real = [one for one in request.context.requirements if not one.name.startswith(SAMPLE)]
    return request.model_copy(update={"context": request.context.model_copy(update={"requirements": real})})


def _relevant_pages(request: AnswerRequest, rewriter: Llm | None) -> list[Page]:
    pages = tidy_pages(request.pages)
    if fits(pages, MAX_PAGES_CHARS):
        return pages
    return pick_pages(request.question, pages, MAX_PAGES_CHARS, search_terms(request.question, rewriter))
