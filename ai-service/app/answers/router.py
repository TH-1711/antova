from fastapi import APIRouter

from app.answers.schemas import AnswerRequest, AnswerResult
from app.answers.service import answer
from app.embedding.deps import ClauseSearchDep
from app.llm.deps import AnswererDep, RewriterDep

router = APIRouter(prefix="/v1/answers", tags=["answers"])


# The explanation is left out when the clause search is off, so the old contract stays as it was.
@router.post("", response_model_exclude_unset=True)
def create_answer(
    request: AnswerRequest, llm: AnswererDep, rewriter: RewriterDep, by_clause: ClauseSearchDep,
) -> AnswerResult:
    return answer(request, llm, rewriter, by_clause)
