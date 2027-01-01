from app.drafts import mock
from app.drafts.agent import write_with_brief
from app.drafts.prompts import CITE, LEARN, SECTIONS, WRITE
from app.drafts.schemas import DraftOutput, DraftRequest, DraftResult, DraftSubject
from app.etl.grounding import as_pages, require_grounded
from app.llm.client import Llm


def write(request: DraftRequest, llm: Llm | None) -> DraftResult:
    if llm is None:
        return mock.draft_with_brief(request, request.brief) if request.brief else mock.draft(request)
    if request.brief:
        # TODO(REL-01): đường soạn theo lời giao việc chưa nhận ca trượt. Spring Boot chưa dùng đường này.
        return write_with_brief(request, request.brief, llm)
    subject = DraftSubject(kind=request.kind, context=request.context, loss_cases=request.loss_cases)
    learn = LEARN if request.loss_cases else ""
    output = llm.ask(WRITE.format(section=SECTIONS[request.kind]) + learn + CITE, subject, DraftOutput)
    require_grounded(output.citations, as_pages(request.context.requirements))
    return DraftResult(mode="API", content=output.content, citations=output.citations)
