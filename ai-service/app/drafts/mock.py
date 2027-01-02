from app.drafts.agent import OWNED
from app.drafts.schemas import Brief, DraftRequest, DraftResult, MissingInfo
from app.shared import Citation, DraftKind, SourcedRequirement

TITLES: dict[DraftKind, str] = {
    "COVER_LETTER": "Đơn dự thầu",
    "CAPABILITY": "Năng lực và kinh nghiệm",
    "TECHNICAL": "Đề xuất kỹ thuật",
    "PERSONNEL": "Nhân sự chủ chốt",
}
MAX_CONTENT = 20_000


def draft(request: DraftRequest) -> DraftResult:
    """GIẢ LẬP: ghép dữ liệu đầu vào vào một khung cố định, không gọi mô hình."""
    # TODO(REL-01): bản giả lập bỏ qua loss_cases, vì ghép bài học vào nội dung sẽ lọt vào hồ sơ nộp đi.
    used = request.context.requirements[:5]
    return DraftResult(mode="MOCK", content=_content(request, used), citations=_cite(used))


def draft_with_brief(request: DraftRequest, brief: Brief) -> DraftResult:
    """GIẢ LẬP: thiếu loại dữ liệu của mình thì hỏi, có bản trước thì ghi thêm dòng [Mẫu] Đã sửa."""
    used = request.context.requirements
    notes = [f"[Mẫu] Theo dặn dò: {text}" for text in brief.preferences]
    if brief.previous:
        notes.append(f"[Mẫu] Đã sửa: {brief.previous.note or f'{len(brief.previous.issues)} lỗi được nêu'}")
    content = "\n".join([*notes, _content(request, used)])
    return DraftResult(
        mode="MOCK",
        content=content[:MAX_CONTENT],
        citations=_cite(used),
        missing=_questions(request) if brief.can_ask else [],
    )


def _questions(request: DraftRequest) -> list[MissingInfo]:
    owned = OWNED[request.kind]
    has_data = any(c.kind in owned for c in request.context.capabilities)
    if has_data or not request.context.requirements:
        return []
    first = request.context.requirements[0]
    question = f"[Mẫu] Cần dữ liệu để đáp ứng: {first.name}"[:500]
    return [MissingInfo(capability_kind=owned[0], question=question, page=first.page)]


def _content(request: DraftRequest, used: list[SourcedRequirement]) -> str:
    context = request.context
    return "\n".join([
        f"[Mẫu] {TITLES[request.kind]}",
        f"Gói thầu: {context.tender.name} ({context.tender.code})",
        f"Kính gửi: {context.tender.investor}",
        "",
        *(["Giá dự thầu: [Cần bổ sung: giá dự thầu, người lập hồ sơ tự điền]"]
          if request.kind == "COVER_LETTER" else []),
        "Yêu cầu cần đáp ứng:",
        *(f"- {r.name}: {r.condition}" for r in used),
        "",
        "Năng lực của công ty:",
        *([f"- {c.name}" for c in context.capabilities[:5]] or ["- [Cần bổ sung: năng lực công ty]"]),
    ])


def _cite(used: list[SourcedRequirement]) -> list[Citation]:
    return [Citation(page=r.page, quote=r.quote) for r in used]
