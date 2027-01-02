"""Trả lời tư vấn. Mã quyết định: đoạn nào được đọc, câu trích nào thật, câu trả lời nào bị bỏ."""

from app.consultations import mock, prompts
from app.consultations.passages import pick
from app.consultations.schemas import (
    ConsultationCitation,
    ConsultationPrompt,
    ConsultationRequest,
    ConsultationResult,
    ModelAnswer,
    Passage,
)
from app.etl.evidence import is_quoted, normalize
from app.llm.client import Llm
from app.llm.masking import mask
from app.service.bid_price import find_bid_prices, mentions_bid_price
from app.service.numbers import find_numbers


def consult(request: ConsultationRequest, llm: Llm | None) -> ConsultationResult:
    mode = "MOCK" if llm is None else "API"
    nothing = ConsultationResult(mode=mode, found=False, answer="", citations=[])
    # Hỏi giá thì từ chối ngay, không đọc tài liệu và không gọi mô hình.
    if mentions_bid_price(request.question):
        return nothing
    passages = pick(request.question, request.documents)
    if not passages:
        return nothing
    if llm is None:
        output = mock.answer(request.question, passages)
    else:
        prompt = ConsultationPrompt(department=request.department, question=request.question, passages=passages)
        output = llm.ask(prompts.BASE, prompt, ModelAnswer)
    return _checked(output, passages, nothing)


def _checked(output: ModelAnswer, passages: list[Passage], nothing: ConsultationResult) -> ConsultationResult:
    """Một câu trích không khớp, một con số không có trong câu trích, hay có giá: bỏ cả câu trả lời."""
    known = {passage.number: passage for passage in passages}
    if not output.found or not _quotes_proven(output, known) or not _safe(output):
        return nothing
    return ConsultationResult(
        mode=nothing.mode,
        found=True,
        answer=mask(output.answer),
        citations=[
            ConsultationCitation(document_id=known[c.passage].document_id, quote=mask(c.quote))
            for c in output.citations
        ],
    )


def _quotes_proven(output: ModelAnswer, known: dict[int, Passage]) -> bool:
    return bool(output.citations) and all(
        c.passage in known and is_quoted(normalize(known[c.passage].text), c.quote) for c in output.citations
    )


def _safe(output: ModelAnswer) -> bool:
    """Có câu trả lời, không nêu giá, và mọi con số đều nằm trong câu trích."""
    quoted = {number.key for citation in output.citations for number in find_numbers(citation.quote)}
    unsourced = any(number.key not in quoted for number in find_numbers(output.answer))
    priced = any(find_bid_prices(text) for text in (output.answer, *(c.quote for c in output.citations)))
    return bool(output.answer.strip()) and not unsourced and not priced
