"""GIẢ LẬP tư vấn: chép đoạn khớp nhất làm câu trả lời, không gọi mô hình."""

from app.consultations.passages import terms
from app.consultations.schemas import ModelAnswer, ModelCitation, Passage

MAX_QUOTE = 600


def answer(question: str, passages: list[Passage]) -> ModelAnswer:
    # TODO(M2-AI): chế độ mock chỉ để demo luồng, không phải kết quả của AI.
    best = passages[0]
    # Không có mô hình để xét liên quan, nên đòi đoạn phải có quá nửa số từ của câu hỏi.
    wanted = terms(question)
    if len(wanted & terms(f"{best.title}\n{best.text}")) * 2 <= len(wanted):
        return ModelAnswer(found=False, answer="", citations=[])    # Trích trọn các dòng đầu, để câu trích không bị cắt giữa từ.
    quote = ""
    for line in best.text.splitlines():
        if quote and len(quote) + len(line) > MAX_QUOTE:
            break
        quote = f"{quote}\n{line}" if quote else line
    return ModelAnswer(
        found=True,
        answer=f"[Mẫu] Đoạn gần nhất với câu hỏi:\n{quote}"[:4000],
        citations=[ModelCitation(passage=best.number, quote=quote[:2000])],
    )
