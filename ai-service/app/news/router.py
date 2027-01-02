from typing import Annotated

from fastapi import APIRouter, Depends, Request

from app.clients.press import PressClient
from app.llm.deps import AnswererDep
from app.news.schemas import NewsRequest, NewsResult
from app.news.service import find_news

router = APIRouter(prefix="/v1/investor-news", tags=["news"])


def get_press(request: Request) -> PressClient:
    """Opened once by lifespan in main.py."""
    return request.app.state.press


# The model of TovaBot: once SmartBot is switched on it labels the news, alone.
@router.post("")
def create_news(
    request: NewsRequest, press: Annotated[PressClient, Depends(get_press)], llm: AnswererDep,
) -> NewsResult:
    return find_news(request, press, llm)
