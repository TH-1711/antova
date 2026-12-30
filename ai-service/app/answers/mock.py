from app.answers.schemas import AnswerRequest, AnswerResult
from app.shared import Citation


def answer(request: AnswerRequest) -> AnswerResult:
    """GIẢ LẬP: luôn dẫn yêu cầu đầu tiên đã trích, không đọc câu hỏi."""
    requirements = request.context.requirements
    if not requirements:
        return AnswerResult(
            mode="MOCK",
            found=False,
            answer="[Mẫu] Gói này chưa có yêu cầu nào được trích nên chưa có căn cứ để trả lời.",
            citations=[],
        )
    first = requirements[0]
    return AnswerResult(
        mode="MOCK",
        found=True,
        answer=f"[Mẫu] Câu trả lời minh họa. HSMT có yêu cầu “{first.name}”: {first.condition}.",
        citations=[Citation(page=first.page, quote=first.quote)],
    )
