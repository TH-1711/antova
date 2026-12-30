from app.answers import mock
from app.answers.schemas import AnswerOutput, AnswerRequest, AnswerResult
from app.errors import ModelError
from app.etl.grounding import as_pages, require_grounded
from app.etl.relevance import pick_pages
from app.etl.tidy import tidy_pages
from app.llm.client import Llm

# Khoảng 10 trang HSMT. Cả bộ dài gấp nhiều lần giới hạn của mô hình và tốn token cho mỗi câu hỏi.
MAX_PAGES_CHARS = 24_000

INSTRUCTIONS = (
    "Trả lời question dựa trên pages (các trang HSMT liên quan nhất, có thể không phải toàn bộ) và context "
    "(yêu cầu đã trích, năng lực công ty). "
    "Dưới 200 từ, không dùng Markdown. citations chép nguyên văn câu làm căn cứ và số trang, lấy từ pages "
    "hoặc requirements. Không có căn cứ nào thì đặt found là false, citations rỗng, nói là "
    "chưa tìm thấy trong các trang đã đọc, không kết luận HSMT không có, và nói cần thêm tài liệu gì."
)


def answer(request: AnswerRequest, llm: Llm | None) -> AnswerResult:
    if llm is None:
        return mock.answer(request)
    pages = pick_pages(request.question, tidy_pages(request.pages), MAX_PAGES_CHARS)
    output = llm.ask(INSTRUCTIONS, request.model_copy(update={"pages": pages}), AnswerOutput)
    if not output.found:
        return AnswerResult(mode="API", found=False, answer=output.answer, citations=[])
    if not output.citations:
        raise ModelError("AI trả lời mà không dẫn nguồn. Vui lòng hỏi lại.")
    require_grounded(output.citations, pages + as_pages(request.context.requirements))
    return AnswerResult(mode="API", found=True, answer=output.answer, citations=output.citations)
