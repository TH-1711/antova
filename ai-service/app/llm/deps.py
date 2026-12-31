from typing import Annotated

from fastapi import Depends, Request

from app.llm.client import Llm


def get_llm(request: Request) -> Llm | None:
    """None nghĩa là chế độ mock. Giá trị do lifespan trong main.py đặt."""
    return request.app.state.llm


LlmDep = Annotated[Llm | None, Depends(get_llm)]


def get_answerer(request: Request, llm: LlmDep) -> Llm | None:
    """The model of TovaBot: SmartBot when chosen in the settings, else the same model as the rest."""
    return request.app.state.answerer or llm


AnswererDep = Annotated[Llm | None, Depends(get_answerer)]


def get_rewriter(request: Request) -> Llm | None:
    """Mô hình nhỏ viết lại câu hỏi. None ở chế độ mock."""
    return request.app.state.rewriter


RewriterDep = Annotated[Llm | None, Depends(get_rewriter)]
