from app.errors import ModelError
from app.etl.evidence import is_quoted, normalize
from app.etl.grounding import as_pages, require_grounded
from app.llm.client import Llm
from app.risks import mock
from app.risks.schemas import (
    Check, CitedRequirement, ExplainedWarning, RiskOutput, RiskRequest, RiskResult, Warning, WarningExplanation,
)
from app.shared import Citation, SourcedRequirement

INSTRUCTIONS = (
    "So hồ sơ đang soạn (drafts), năng lực công ty và yêu cầu của gói thầu (context) với các ca trượt cũ "
    "(lossCases). Chỉ nêu cảnh báo khi hồ sơ này có nguy cơ lặp lại lý do trượt của một ca. Mỗi cảnh báo gồm "
    "title, detail nói rõ thiếu gì và cách khắc phục, severity, lossCaseId là id của ca liên quan, "
    "page và quote chép đúng từ requirements. Không có rủi ro nào thì trả warnings rỗng."
)


def scan(request: RiskRequest, llm: Llm | None) -> RiskResult:
    if llm is None:
        sample = mock.scan(request)
        return RiskResult(mode=sample.mode, warnings=[_explained(warning, request) for warning in sample.warnings])
    output = llm.ask(INSTRUCTIONS, request, RiskOutput)
    known = {case.id for case in request.loss_cases}
    if any(w.loss_case_id not in known for w in output.warnings):
        raise ModelError("AI dẫn một ca trượt không có trong danh sách. Vui lòng chạy lại.")
    require_grounded(
        [Citation(page=w.page, quote=w.quote) for w in output.warnings],
        as_pages(request.context.requirements),
    )
    return RiskResult(mode="API", warnings=[_explained(warning, request) for warning in output.warnings])


def _explained(warning: Warning, request: RiskRequest) -> ExplainedWarning:
    """Adds what code can vouch for: the old case exists, and the quote is the text of a requirement."""
    fields = warning.model_dump(exclude={"explanation"})
    case = next((one for one in request.loss_cases if one.id == warning.loss_case_id), None)
    if case is None:
        return ExplainedWarning(**fields)
    requirement = _cited(warning, request.context.requirements)
    checks: list[Check] = ["LOSS_CASE_EXISTS"]
    if requirement:
        checks.append("QUOTE_IN_REQUIREMENT")
    explanation = WarningExplanation(
        loss_case=case, requirement=requirement, checks=checks,
        same_category=normalize(case.category) == normalize(request.context.tender.category),
    )
    return ExplainedWarning(**fields, explanation=explanation)


def _cited(warning: Warning, requirements: list[SourcedRequirement]) -> CitedRequirement | None:
    """The one requirement whose quote, on the page the warning names, holds the quote of the warning."""
    found = [
        one for one in requirements
        if one.page == warning.page and is_quoted(normalize(one.quote), warning.quote)
    ]
    if len(found) != 1:
        return None
    return CitedRequirement(name=found[0].name, condition=found[0].condition, page=found[0].page, quote=found[0].quote)
