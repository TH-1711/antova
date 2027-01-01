from fastapi import APIRouter

from app.diffs.schemas import DiffRequest, DiffResult
from app.diffs.service import diff

router = APIRouter(prefix="/v1/document-diffs", tags=["diffs"])


@router.post("")
def create_diff(request: DiffRequest) -> DiffResult:
    return diff(request)
