from fastapi import APIRouter

from app.llm.deps import LlmDep
from app.work_packages.schemas import WorkPackageRequest, WorkPackageResult
from app.work_packages.service import prepare_package

router = APIRouter(prefix="/v1/work-packages", tags=["work-packages"])


@router.post("")
def create_work_package(request: WorkPackageRequest, llm: LlmDep) -> WorkPackageResult:
    return prepare_package(request, llm)
