from fastapi import APIRouter

from app.llm.deps import LlmDep
from app.risks.schemas import RiskRequest, RiskResult
from app.risks.service import scan

router = APIRouter(prefix="/v1/risk-scans", tags=["risks"])


@router.post("")
def create_scan(request: RiskRequest, llm: LlmDep) -> RiskResult:
    return scan(request, llm)
