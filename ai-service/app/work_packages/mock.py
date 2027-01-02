"""GIẢ LẬP gói việc: ghép dữ liệu đầu vào vào khung cố định, không gọi mô hình."""

from app.shared import Citation
from app.work_packages.schemas import (
    ChecklistItem,
    Proposal,
    Question,
    WorkPackageRequest,
    WorkPackageResult,
)

MAX_ITEMS = 5
MAX_CONTENT = 20_000


def package(request: WorkPackageRequest, notes: list[str]) -> WorkPackageResult:
    """GIẢ LẬP: thiếu năng lực thì hỏi, agent được đề xuất giao việc thì đề xuất phòng đầu tiên."""
    # TODO(M2-AI): chế độ mock chỉ để demo luồng, không phải kết quả của AI.
    # Cảnh báo lệch số so với số liệu đã chốt chỉ có ở chế độ api.
    used = request.context.requirements[:MAX_ITEMS]
    note = request.previous.note if request.previous else None
    lines = [
        f"[Mẫu] {request.task.title}",
        f"Gói thầu: {request.context.tender.name} ({request.context.tender.code})",
        *([f"[Mẫu] Đã sửa theo ghi chú: {note}"] if note else []),
        *(f"[Mẫu] Đã nhận câu trả lời: {answer}" for answer in request.answers),
        "",
        *(f"- {r.name}: {r.condition}" for r in used),
    ]
    return WorkPackageResult(
        mode="MOCK",
        content="\n".join(lines)[:MAX_CONTENT],
        checklist=[ChecklistItem(text=f"[Mẫu] {r.name}"[:500], done=False, page=r.page) for r in used],
        citations=[Citation(page=r.page, quote=r.quote) for r in used],
        missing=_questions(request),
        proposals=_proposals(request),
        notes=notes,
    )


def _questions(request: WorkPackageRequest) -> list[Question]:
    if "ASK_IF_MISSING" not in request.agent.steps or request.context.capabilities or request.answers:
        return []
    return [Question(question="[Mẫu] Chưa có dữ liệu năng lực cho việc này. Bổ sung giúp thông tin nào đang có?")]


def _proposals(request: WorkPackageRequest) -> list[Proposal]:
    allowed = "PROPOSE_DELEGATION" in request.agent.steps and "PROPOSE_TASK" in request.agent.tools
    if not allowed or not request.departments:
        return []
    first = request.departments[0]
    return [Proposal(department_code=first.code, title=f"[Mẫu] Hỗ trợ: {request.task.title}"[:200],
                     detail=f"[Mẫu] Nhờ {first.name} cung cấp tài liệu phục vụ task này.")]
