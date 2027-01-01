from typing import Annotated

from fastapi import APIRouter, Path, Response

from app.embedding.deps import KnowledgeDep
from app.knowledge.schemas import KnowledgeItem, KnowledgeItemResult
from app.knowledge.service import delete_item, save_item

router = APIRouter(prefix="/v1/knowledge-items", tags=["knowledge"])
ItemId = Annotated[str, Path(min_length=1, max_length=100)]


@router.put("/{item_id}")
def put_item(item_id: ItemId, item: KnowledgeItem, knowledge: KnowledgeDep) -> KnowledgeItemResult:
    return save_item(item_id, item, knowledge.index)


@router.delete("/{item_id}", status_code=204, response_class=Response)
def remove_item(item_id: ItemId, knowledge: KnowledgeDep) -> None:
    delete_item(item_id, knowledge.index)
