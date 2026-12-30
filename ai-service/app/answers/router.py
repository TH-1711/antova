from fastapi import APIRouter

from app.answers.schemas import AnswerRequest, AnswerResult
from app.answers.service import answer
from app.llm.deps import LlmDep

router = APIRouter(prefix="/v1/answers", tags=["answers"])


@router.post("")
def create_answer(request: AnswerRequest, llm: LlmDep) -> AnswerResult:
    return answer(request, llm)
