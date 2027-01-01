import logging

import psycopg

from app.embedding.laws import Law
from app.embedding.store import IndexStore
from app.errors import StoreUnavailable
from app.knowledge.schemas import KnowledgeItem, KnowledgeItemResult

LOG = logging.getLogger(__name__)


def save_item(item_id: str, item: KnowledgeItem, store: IndexStore) -> KnowledgeItemResult:
    """Adds the item or replaces the one with this id. Calling it again with the same body changes nothing."""
    try:
        store.save_law(Law(item_id, item.code.strip(), item.title.strip(), item.valid_from, item.valid_to))
    except psycopg.Error as error:
        raise _unavailable(error) from error
    return KnowledgeItemResult(id=item_id, kind=item.kind, code=item.code.strip())


def delete_item(item_id: str, store: IndexStore) -> None:
    """Removing an item that is not there is not an error: the outcome is the same."""
    try:
        store.delete_law(item_id)
    except psycopg.Error as error:
        raise _unavailable(error) from error


def _unavailable(error: psycopg.Error) -> StoreUnavailable:
    LOG.warning("The knowledge item could not be stored: %s", type(error).__name__)
    return StoreUnavailable("Chưa lưu được vào kho kiến thức. Vui lòng thử lại sau ít phút.")
