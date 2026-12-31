from app.embedding.laws import Law
from app.embedding.store import IndexStore
from app.knowledge.schemas import KnowledgeItem, KnowledgeItemResult


def save_item(item_id: str, item: KnowledgeItem, store: IndexStore) -> KnowledgeItemResult:
    """Adds the item or replaces the one with this id. Calling it again with the same body changes nothing."""
    store.save_law(Law(item_id, item.code.strip(), item.title.strip(), item.valid_from, item.valid_to))
    return KnowledgeItemResult(id=item_id, kind=item.kind, code=item.code.strip())


def delete_item(item_id: str, store: IndexStore) -> None:
    """Removing an item that is not there is not an error: the outcome is the same."""
    store.delete_law(item_id)
