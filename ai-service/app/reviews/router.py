from fastapi import APIRouter

from app.llm.deps import LlmDep
from app.reviews.schemas import ReviewRequest, ReviewResult
from app.reviews.service import review

router = APIRouter(prefix="/v1/draft-reviews", tags=["reviews"])


@router.post("")
def create_review(request: ReviewRequest, llm: LlmDep) -> ReviewResult:
    return review(request, llm)
