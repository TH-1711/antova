"""Soạn theo brief: có dặn dò của công ty, biết hỏi khi thiếu dữ liệu, biết sửa bản trước."""

from app.drafts.prompts import ASK, COVER_ALL, FOLLOW_BRIEF, REVISE, SECTIONS, WRITE
from app.drafts.schemas import (
    AgentOutput,
    AgentTask,
    AskingOutput,
    Brief,
    CapabilityKind,
    DraftRequest,
    DraftResult,
    MissingInfo,
    NumberedContext,
    NumberedRequirement,
)
from app.llm.client import Llm
from app.service.bid_price import mentions_bid_price
from app.shared import BidContext, Citation, DraftKind

# Mỗi loại dữ liệu chỉ thuộc một agent, để hai agent không hỏi người dùng cùng một thứ.
OWNED: dict[DraftKind, tuple[CapabilityKind, ...]] = {
    "COVER_LETTER": ("DOCUMENT",),
    "CAPABILITY": ("FINANCE", "CONTRACT"),
    "TECHNICAL": ("PRODUCT",),
    "PERSONNEL": ("PERSONNEL",),
}
MAX_QUESTIONS = 10


def write_with_brief(request: DraftRequest, brief: Brief, llm: Llm) -> DraftResult:
    context = request.context
    task = AgentTask(kind=request.kind, context=numbered(context), brief=brief)
    output = llm.ask(_instructions(request.kind, brief), task, AskingOutput if brief.can_ask else AgentOutput)
    asked = output.missing if isinstance(output, AskingOutput) else []
    return DraftResult(
        mode="API",
        content=output.content,
        citations=citations(output.used_requirements, context),
        missing=allowed_questions(request.kind, asked, context),
    )


def allowed_questions(kind: DraftKind, asked: list[MissingInfo], context: BidContext) -> list[MissingInfo]:
    """Bỏ câu hỏi ngoài phần việc của agent và câu hỏi giá. Trang không có thật thì để trống, vẫn giữ câu hỏi."""
    pages = {requirement.page for requirement in context.requirements}
    return [
        item.model_copy(update={"page": item.page if item.page in pages else None})
        for item in asked
        if item.capability_kind in OWNED[kind] and not mentions_bid_price(item.question)
    ][:MAX_QUESTIONS]


def _instructions(kind: DraftKind, brief: Brief) -> str:
    parts = [WRITE.format(section=SECTIONS[kind]), COVER_ALL, FOLLOW_BRIEF]
    if brief.previous:
        parts.append(REVISE)
    if brief.can_ask:
        parts.append(ASK.format(kinds=", ".join(OWNED[kind])))
    return "".join(parts).strip()


def numbered(context: BidContext) -> NumberedContext:
    """Mô hình chỉ vào yêu cầu bằng số thứ tự, không chép lại trang và câu trích."""
    return NumberedContext(
        tender=context.tender,
        requirements=[
            NumberedRequirement(number=number, **requirement.model_dump())
            for number, requirement in enumerate(context.requirements, 1)
        ],
        capabilities=context.capabilities,
    )


def citations(used: list[int], context: BidContext) -> list[Citation]:
    """Trang và câu trích lấy từ yêu cầu gốc, mô hình không có chỗ để bịa. Số ngoài danh sách thì bỏ."""
    numbers = set(used)
    return [
        Citation(page=requirement.page, quote=requirement.quote)
        for number, requirement in enumerate(context.requirements, 1)
        if number in numbers
    ]
