from app.answers import mock
from app.answers.schemas import AnswerOutput, AnswerRequest, AnswerResult
from app.errors import ModelError
from app.etl.grounding import as_pages, require_grounded
from app.llm.access import require_real_ai
from app.llm.client import Llm

INSTRUCTIONS = (
    "Trả lời question dựa trên pages (nội dung HSMT) và context (yêu cầu đã trích, năng lực công ty). "
    "Dưới 200 từ, không dùng Markdown. citations chép nguyên văn câu làm căn cứ và số trang, lấy từ pages "
    "hoặc requirements. Không có căn cứ nào thì đặt found là false, citations rỗng và nói cần thêm tài liệu gì."
)


def answer(request: AnswerRequest, llm: Llm | None) -> AnswerResult:
    if llm is None:
        return mock.answer(request)
    require_real_ai(request)
    output = llm.ask(INSTRUCTIONS, request, AnswerOutput)
    if not output.found:
        return AnswerResult(mode="API", found=False, answer=output.answer, citations=[])
    if not output.citations:
        raise ModelError("AI trả lời mà không dẫn nguồn. Vui lòng hỏi lại.")
    require_grounded(output.citations, request.pages + as_pages(request.context.requirements))
    return AnswerResult(mode="API", found=True, answer=output.answer, citations=output.citations)
