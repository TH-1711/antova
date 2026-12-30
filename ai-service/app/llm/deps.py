from typing import Annotated

from fastapi import Depends, Request

from app.llm.client import Llm


def get_llm(request: Request) -> Llm | None:
    """None nghĩa là chế độ mock. Giá trị do lifespan trong main.py đặt."""
    return request.app.state.llm


LlmDep = Annotated[Llm | None, Depends(get_llm)]
