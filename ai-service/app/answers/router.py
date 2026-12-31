from fastapi import APIRouter

from app.answers.schemas import AnswerRequest, AnswerResult
from app.answers.service import answer
from app.llm.deps import AnswererDep, RewriterDep

router = APIRouter(prefix="/v1/answers", tags=["answers"])


@router.post("")
def create_answer(request: AnswerRequest, llm: AnswererDep, rewriter: RewriterDep) -> AnswerResult:
    return answer(request, llm, rewriter)
