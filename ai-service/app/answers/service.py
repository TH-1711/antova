from app.answers import mock
from app.answers.rewriting import search_terms
from app.answers.schemas import AnswerOutput, AnswerRequest, AnswerResult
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


def answer(request: AnswerRequest, llm: Llm | None, rewriter: Llm | None = None) -> AnswerResult:
    """rewriter viết lại câu hỏi trước khi tìm trang. Không có hoặc bị lỗi thì tìm bằng câu hỏi gốc."""
    if llm is None:
        return mock.answer(request)
    request = _without_samples(request)
    pages = _relevant_pages(request, rewriter)
    output = llm.ask(INSTRUCTIONS, request.model_copy(update={"pages": pages}), AnswerOutput)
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
