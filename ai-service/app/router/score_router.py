from fastapi import APIRouter

from app.model.score import ScoreRequest, ScoreResponse
from app.service.score_request import score_request

router = APIRouter(prefix="/v1/score", tags=["score"])


@router.post("")
def create_score(request: ScoreRequest) -> ScoreResponse:
    return score_request(request)
