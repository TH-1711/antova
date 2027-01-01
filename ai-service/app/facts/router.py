from fastapi import APIRouter

from app.facts.schemas import FactsRequest, FactsResult
from app.facts.service import extract_facts
from app.llm.deps import LlmDep

router = APIRouter(prefix="/v1/company-facts", tags=["facts"])


@router.post("")
def create_facts(request: FactsRequest, llm: LlmDep) -> FactsResult:
    return extract_facts(request, llm)
