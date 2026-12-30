from app.drafts.schemas import DraftRequest, DraftResult
from app.shared import Citation

TITLES = {
    "COVER_LETTER": "Đơn dự thầu",
    "CAPABILITY": "Năng lực và kinh nghiệm",
    "TECHNICAL": "Đề xuất kỹ thuật",
}


def draft(request: DraftRequest) -> DraftResult:
    """GIẢ LẬP: ghép dữ liệu đầu vào vào một khung cố định, không gọi mô hình."""
    context = request.context
    used = context.requirements[:5]
    lines = [
        f"[Mẫu] {TITLES[request.kind]}",
        f"Gói thầu: {context.tender.name} ({context.tender.code})",
        f"Kính gửi: {context.tender.investor}",
        "",
        "Yêu cầu cần đáp ứng:",
        *(f"- {r.name}: {r.condition}" for r in used),
        "",
        "Năng lực của công ty:",
        *([f"- {c.name}" for c in context.capabilities[:5]] or ["- [Cần bổ sung: năng lực công ty]"]),
    ]
    return DraftResult(
        mode="MOCK",
        content="\n".join(lines),
        citations=[Citation(page=r.page, quote=r.quote) for r in used],
    )
