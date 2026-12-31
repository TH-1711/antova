import logging

from app.llm.client import Llm
from app.reviews import mock
from app.reviews.checks import check
from app.reviews.schemas import Finding, Issue, ReviewOutput, ReviewRequest, ReviewResult, ReviewTask

LOG = logging.getLogger(__name__)

INSTRUCTIONS = (
    "Bạn là người soi bản nháp, không phải người soạn. draft là một mục của hồ sơ dự thầu, kind cho biết mục nào: "
    "COVER_LETTER là đơn dự thầu, CAPABILITY là năng lực và kinh nghiệm, TECHNICAL là đề xuất kỹ thuật, "
    "PERSONNEL là nhân sự. So draft với requirements, capabilities và các ca trượt cũ (lossCases), rồi nêu tối đa 5 "
    "điểm yếu đáng sửa nhất, nặng nhất trước. "
    "Mức BLOCKER chỉ dùng khi nội dung sai hoặc trái với context, bịa số liệu, khẳng định hay cam kết điều về "
    "công ty mà capabilities không có, hoặc bỏ sót điều một yêu cầu đòi hỏi "
    "dù capabilities đã có dữ liệu. Còn lại là SUGGESTION. "
    "Không nêu chỗ đã ghi [Cần bổ sung: ...], phần đó đã có bước khác kiểm. "
    "Không kết luận đạt hay không đạt, không viết lại bản nháp. "
    "text nói rõ sai ở đâu và sửa thế nào, dưới 60 từ, gọi yêu cầu và ca trượt bằng tên, không ghi id. "
    "page là trang của yêu cầu liên quan. lossCaseId là id của ca trượt có cùng lý do, không có thì null. "
    "Không thấy điểm yếu nào thì trả issues rỗng."
)


def review(request: ReviewRequest, llm: Llm | None) -> ReviewResult:
    mode = "MOCK" if llm is None else "API"
    issues = check(request)
    if any(issue.level == "BLOCKER" for issue in issues):
        return ReviewResult(mode=mode, issues=issues)
    findings = mock.find(request) if llm is None else _ask(request, llm)
    return ReviewResult(mode=mode, issues=issues + _trusted(findings, request))


def _ask(request: ReviewRequest, llm: Llm) -> list[Finding]:
    task = ReviewTask(
        kind=request.kind, context=request.context, draft=request.draft.content, loss_cases=request.loss_cases,
    )
    return llm.ask(INSTRUCTIONS, task, ReviewOutput).issues


def _trusted(findings: list[Finding], request: ReviewRequest) -> list[Issue]:
    """Bỏ ý dẫn trang hoặc ca trượt không có thật. Ca không có căn cứ thì chỉ được gợi ý."""
    pages = {requirement.page for requirement in request.context.requirements}
    has_source = {case.id: case.has_source for case in request.loss_cases}
    real = [
        f for f in findings
        if (f.page is None or f.page in pages) and (f.loss_case_id is None or f.loss_case_id in has_source)
    ]
    if len(real) < len(findings):
        LOG.warning("Bỏ %s ý soi dẫn trang hoặc ca trượt không có thật", len(findings) - len(real))
    issues = []
    for finding in real:
        weak = finding.loss_case_id is not None and not has_source[finding.loss_case_id]
        level = "SUGGESTION" if weak else finding.level
        issues.append(Issue(source="REVIEWER", **finding.model_dump() | {"level": level}))
    return issues
