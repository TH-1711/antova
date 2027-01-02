"""Chế độ api: gửi việc cho mô hình, rồi mã quyết định phần nào của câu trả lời được giữ lại."""

from app.drafts.agent import citations, numbered
from app.errors import DocumentTooLong, ModelError
from app.llm.client import Llm
from app.model.problem import Problem, ProblemCode
from app.service.bid_price import mentions_bid_price
from app.service.guardrail import check_draft, check_input
from app.shared import BidContext
from app.work_packages import prompts
from app.work_packages.schemas import (
    ChecklistItem,
    ModelProposal,
    Proposal,
    Question,
    WorkOutput,
    WorkPackageRequest,
    WorkPackageResult,
    WorkPrompt,
)

MAX_PROPOSALS = 3
MAX_QUESTIONS = 10


def write_package(request: WorkPackageRequest, notes: list[str], llm: Llm) -> WorkPackageResult:
    context = request.context
    warnings = _check_input(context)
    task = WorkPrompt(
        agent=request.agent, task=request.task, context=numbered(context), loss_cases=request.loss_cases,
        previous=request.previous, answers=request.answers, departments=request.departments, notes=notes,
    )
    output = llm.ask(_instructions(request), task, WorkOutput)
    cited = citations(output.used_requirements, context)
    warnings += _check_content(context, output.content, notes)
    return WorkPackageResult(
        mode="API",
        content=output.content,
        checklist=[_item(item.text, item.done, item.requirement, context) for item in output.checklist],
        citations=cited,
        missing=_questions(request, output),
        proposals=_proposals(request, output.proposals),
        notes=[*notes, *warnings],
    )


def _instructions(request: WorkPackageRequest) -> str:
    steps = request.agent.steps
    parts = [prompts.BASE, *(text for step, text in prompts.STEPS.items() if step in steps)]
    parts.append(prompts.ASK if "ASK_IF_MISSING" in steps else prompts.NO_ASK)
    parts.append(prompts.DELEGATE if _may_delegate(request) else prompts.NO_DELEGATE)
    if request.previous:
        parts.append(prompts.REVISE)
    if request.loss_cases:
        parts.append(prompts.LEARN)
    return "".join(parts).strip()


def _check_input(context: BidContext) -> list[str]:
    problems = check_input(context, [])
    if any(p.code == ProblemCode.INPUT_TOO_LONG for p in problems):
        raise DocumentTooLong("Yêu cầu và năng lực của task quá dài để AI xử lý một lượt. Tách nhỏ task.")
    return [
        f"Trang {p.page} của HSMT có câu giống lệnh cho AI, hãy đọc lại trang đó."
        for p in problems if p.code == ProblemCode.INSTRUCTION_IN_DOCUMENT
    ]


def _check_content(context: BidContext, content: str, notes: list[str]) -> list[str]:
    """Giá lọt vào bản nháp thì bỏ cả lần chạy. Số lạ thì báo cho người duyệt. Số do tool tính là số có nguồn."""
    problems: list[Problem] = check_draft(context, content, [])
    if any(p.code == ProblemCode.BID_PRICE_FOUND for p in problems):
        raise ModelError("AI viết giá dự thầu vào bản nháp. Vui lòng chạy lại.")
    known = " ".join(notes)
    return [
        f"Con số {p.detail} trong bản nháp không có trong dữ liệu, kiểm lại trước khi duyệt."
        for p in problems if p.code == ProblemCode.NUMBER_WITHOUT_SOURCE and p.detail not in known
    ]


def _item(text: str, done: bool, number: int | None, context: BidContext) -> ChecklistItem:
    return ChecklistItem(text=text, done=done, page=_page(number, context))


def _page(number: int | None, context: BidContext) -> int | None:
    """Trang lấy từ yêu cầu gốc, số ngoài danh sách thì để trống."""
    inside = number is not None and 0 < number <= len(context.requirements)
    return context.requirements[number - 1].page if inside else None


def _questions(request: WorkPackageRequest, output: WorkOutput) -> list[Question]:
    if "ASK_IF_MISSING" not in request.agent.steps:
        return []
    return [
        Question(question=item.question, page=_page(item.requirement, request.context))
        for item in output.missing if not mentions_bid_price(item.question)
    ][:MAX_QUESTIONS]


def _may_delegate(request: WorkPackageRequest) -> bool:
    return "PROPOSE_DELEGATION" in request.agent.steps and "PROPOSE_TASK" in request.agent.tools


def _proposals(request: WorkPackageRequest, proposals: list[ModelProposal]) -> list[Proposal]:
    if not _may_delegate(request):
        return []
    known = {department.code for department in request.departments}
    return [
        Proposal(department_code=p.department_code, title=p.title, detail=p.detail)
        for p in proposals
        if p.department_code in known and not mentions_bid_price(f"{p.title}\n{p.detail}")
    ][:MAX_PROPOSALS]
