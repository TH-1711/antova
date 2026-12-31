from typing import Annotated

from fastapi import Depends, Request

from app.embedding.search import ClauseSearch


def uses_clause_search(request: Request) -> bool:
    """True when TovaBot searches clause by clause. Set by lifespan in main.py."""
    return request.app.state.clause_search


ClauseSearchDep = Annotated[bool, Depends(uses_clause_search)]


def get_knowledge(request: Request) -> ClauseSearch:
    """Where tenders are kept between requests, and the embedding model when one is configured."""
    return request.app.state.knowledge


KnowledgeDep = Annotated[ClauseSearch, Depends(get_knowledge)]


def get_search(knowledge: KnowledgeDep, by_clause: ClauseSearchDep) -> ClauseSearch | None:
    """None when TovaBot searches whole pages."""
    return knowledge if by_clause else None


SearchDep = Annotated[ClauseSearch | None, Depends(get_search)]
