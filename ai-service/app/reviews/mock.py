from app.reviews.schemas import MAX_TEXT, Finding, ReviewRequest


def find(request: ReviewRequest) -> list[Finding]:
    """GIẢ LẬP: bản đầu luôn có một lỗi phải sửa, bản đã sửa thì hết, để thử được cả vòng lặp."""
    if "[Mẫu] Đã sửa" in request.draft.content or not request.context.requirements:
        return []
    first = request.context.requirements[0]
    case = next((c for c in request.loss_cases if c.has_source), None)
    lesson = f" Ca cũ từng trượt vì: {case.reason}" if case else ""
    return [Finding(
        level="BLOCKER",
        text=f"[Mẫu] Nói rõ hơn cách đáp ứng: {first.name}.{lesson}"[:MAX_TEXT],
        page=first.page,
        loss_case_id=case.id if case else None,
    )]
