"""The knowledge base when its database fails: a named error the backend can show, never a bare 500."""

import psycopg
import pytest
from fastapi.testclient import TestClient

from app.embedding.deps import get_knowledge
from app.embedding.search import ClauseSearch
from app.embedding.store import MemoryIndex
from app.main import app

DECREE = {"kind": "LAW", "code": "99/2099/NĐ-CP", "title": "Nghị định minh họa", "validFrom": "2000-01-01"}


class Down(MemoryIndex):
    def save_law(self, *args):
        raise psycopg.OperationalError("connection refused")

    def delete_law(self, *args):
        raise psycopg.OperationalError("connection refused")


@pytest.mark.parametrize("method", ["put", "delete"])
def test_a_database_that_is_down_is_a_named_error(client: TestClient, method: str) -> None:
    app.dependency_overrides[get_knowledge] = lambda: ClauseSearch(Down())

    response = client.request(method, "/v1/knowledge-items/x", json=DECREE if method == "put" else None)

    assert response.status_code == 503
    assert response.json() == {"detail": "Chưa lưu được vào kho kiến thức. Vui lòng thử lại sau ít phút."}
