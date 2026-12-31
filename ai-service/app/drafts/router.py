from fastapi import APIRouter

from app.drafts.schemas import DraftRequest, DraftResult
from app.drafts.service import write
from app.llm.deps import LlmDep

router = APIRouter(prefix="/v1/drafts", tags=["drafts"])


# Không có brief thì không trả missing, giữ đúng hợp đồng cũ.
@router.post("", response_model_exclude_unset=True)
def create_draft(request: DraftRequest, llm: LlmDep) -> DraftResult:
    return write(request, llm)
