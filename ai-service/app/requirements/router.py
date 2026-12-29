from fastapi import APIRouter

from app.requirements.schemas import ExtractionRequest, ExtractionResult
from app.requirements.service import extract

router = APIRouter(prefix="/v1/requirement-extractions", tags=["requirements"])


@router.post("")
def create_extraction(request: ExtractionRequest) -> ExtractionResult:
    return ExtractionResult(requirements=extract(request.tender_code))
