from typing import Annotated

from fastapi import Depends, Request


def uses_clause_search(request: Request) -> bool:
    """True when TovaBot searches clause by clause. Set by lifespan in main.py."""
    return request.app.state.clause_search


ClauseSearchDep = Annotated[bool, Depends(uses_clause_search)]
