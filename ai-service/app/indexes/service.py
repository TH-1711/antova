from app.embedding.search import ClauseSearch, finish_vectors, index_clauses
from app.indexes.schemas import MAX_LISTED, IndexRequest, IndexResult, OpenLink


def index_document(request: IndexRequest, search: ClauseSearch) -> IndexResult:
    """Splits the tender, links its clauses and stores them. Calling it again with the same pages changes nothing."""
    graph, vectors = index_clauses(search, (request.company_id, request.tender_id), request.pages)
    open_links = [link for link in graph.links if link.target is None]
    return IndexResult(
        clauses=len(graph.clauses),
        links=len(graph.links),
        unresolved_links=[OpenLink(page=link.page, quote=link.quote) for link in open_links[:MAX_LISTED]],
        unresolved_link_count=len(open_links),
        empty_pages=[page.page for page in request.pages if not page.text.strip()],
        vectors=vectors,
    )


def finish_index(request: IndexRequest, search: ClauseSearch) -> None:
    """Makes the vectors the index command had no time for. Runs after its response was sent."""
    finish_vectors(search, (request.company_id, request.tender_id), request.pages)
