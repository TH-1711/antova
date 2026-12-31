from fastapi import APIRouter

from app.llm.deps import LlmDep
from app.requirements.schemas import ExtractionRequest, ExtractionResult
from app.requirements.service import extract

router = APIRouter(prefix="/v1/requirement-extractions", tags=["requirements"])


# Trường chỉ dành cho HSMT dài thì không trả ở các trường hợp khác, giữ đúng hợp đồng cũ.
@router.post("", response_model_exclude_unset=True)
def create_extraction(request: ExtractionRequest, llm: LlmDep) -> ExtractionResult:
    return extract(request, llm)
