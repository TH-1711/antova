from fastapi import APIRouter

from app.consultations.schemas import ConsultationRequest, ConsultationResult
from app.consultations.service import consult
from app.llm.deps import LlmDep

router = APIRouter(prefix="/v1/consultations", tags=["consultations"])


@router.post("")
def create_consultation(request: ConsultationRequest, llm: LlmDep) -> ConsultationResult:
    return consult(request, llm)
