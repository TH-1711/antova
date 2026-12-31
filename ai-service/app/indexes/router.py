from fastapi import APIRouter

from app.embedding.deps import KnowledgeDep
from app.indexes.schemas import IndexRequest, IndexResult
from app.indexes.service import index_document

router = APIRouter(prefix="/v1/document-indexes", tags=["indexes"])


@router.post("")
def create_index(request: IndexRequest, knowledge: KnowledgeDep) -> IndexResult:
    return index_document(request, knowledge)
