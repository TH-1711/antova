from app.risks.schemas import ExplainedWarning, RiskRequest, RiskResult


def scan(request: RiskRequest) -> RiskResult:
    """GIẢ LẬP: ghép lần lượt ca trượt với yêu cầu, không phân tích nội dung."""
    severities = ("HIGH", "MEDIUM", "LOW")
    pairs = zip(severities, request.loss_cases, request.context.requirements, strict=False)
    return RiskResult(
        mode="MOCK",
        warnings=[
            ExplainedWarning(
                title=f"[Mẫu] Kiểm tra lại: {requirement.name}"[:300],
                detail=f"Cảnh báo minh họa. Bài học từ ca cũ: {case.lesson}",
                severity=severity,
                loss_case_id=case.id,
                page=requirement.page,
                quote=requirement.quote,
            )
            for severity, case, requirement in pairs
        ],
    )
