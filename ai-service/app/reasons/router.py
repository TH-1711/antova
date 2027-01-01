from fastapi import APIRouter

from app.llm.deps import AnswererDep
from app.reasons.schemas import ReasonRequest, ReasonResult
from app.reasons.service import read

router = APIRouter(prefix="/v1/reason-readings", tags=["reasons"])


@router.post("")
def create_reading(request: ReasonRequest, llm: AnswererDep) -> ReasonResult:
    return read(request, llm)
