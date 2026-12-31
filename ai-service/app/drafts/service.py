from app.drafts import mock
from app.drafts.agent import write_with_brief
from app.drafts.prompts import CITE, SECTIONS, WRITE
from app.drafts.schemas import DraftOutput, DraftRequest, DraftResult, DraftSubject
from app.etl.grounding import as_pages, require_grounded
from app.llm.client import Llm


def write(request: DraftRequest, llm: Llm | None) -> DraftResult:
    if llm is None:
        return mock.draft_with_brief(request, request.brief) if request.brief else mock.draft(request)
    if request.brief:
        return write_with_brief(request, request.brief, llm)
    subject = DraftSubject(kind=request.kind, context=request.context)
    output = llm.ask(WRITE.format(section=SECTIONS[request.kind]) + CITE, subject, DraftOutput)
    require_grounded(output.citations, as_pages(request.context.requirements))
    return DraftResult(mode="API", content=output.content, citations=output.citations)
