from fastapi import APIRouter, BackgroundTasks

from app.embedding.deps import KnowledgeDep
from app.indexes.schemas import IndexRequest, IndexResult
from app.indexes.service import finish_index, index_document

router = APIRouter(prefix="/v1/document-indexes", tags=["indexes"])


@router.post("")
def create_index(request: IndexRequest, knowledge: KnowledgeDep, later: BackgroundTasks) -> IndexResult:
    result = index_document(request, knowledge)
    if knowledge.embedder is not None and result.vectors < result.clauses:
        # A slow embedding model: the answer goes out now, the remaining vectors are made after it.
        later.add_task(finish_index, request, knowledge)
    return result
