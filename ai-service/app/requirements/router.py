from fastapi import APIRouter

from app.llm.deps import LlmDep
from app.requirements.schemas import ExtractionRequest, ExtractionResult
from app.requirements.service import extract

router = APIRouter(prefix="/v1/requirement-extractions", tags=["requirements"])


@router.post("")
def create_extraction(request: ExtractionRequest, llm: LlmDep) -> ExtractionResult:
    return extract(request, llm)
