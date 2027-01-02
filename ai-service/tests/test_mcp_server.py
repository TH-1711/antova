"""The MCP server "laws" of this service: what it answers to the client of the gateway, to the older form of the
protocol, and to requests it must refuse."""

from datetime import date
from typing import Any

import psycopg
import pytest
from fastapi.testclient import TestClient

from app.embedding.laws import Law
from app.embedding.store import MemoryIndex
from app.main import app
from app.mcp.client import LEGACY, META, MODERN, ToolFailed
from app.mcp.gateway import McpGateway, open_gateway
from app.mcp.law_server import LAW_VALIDITY, LAWS_SERVER, MAX_CODES, law_server
from app.mcp.router import get_tool_servers
from app.mcp.server import ToolServer, local_client

DECREE, OLD_DECREE, BIDDING_LAW = "24/2024/NĐ-CP", "63/2014/NĐ-CP", "Luật Đấu thầu"
TODAY = "2026-06-01"
# The message of a database error names the host. The log must not.
REFUSED = "connection to 10.0.0.9 refused"


def index() -> MemoryIndex:
    store = MemoryIndex()
    store.save_law(Law("l1", DECREE, "Nghị định về lựa chọn nhà thầu", date(2024, 2, 27)))
    store.save_law(Law("l2", OLD_DECREE, "Nghị định cũ", date(2014, 8, 15), date(2024, 2, 26)))
    # A law and the one it replaced, loaded under the same name.
    store.save_law(Law("l3", BIDDING_LAW, "Luật Đấu thầu 2013", date(2014, 7, 1), date(2023, 12, 31)))
    store.save_law(Law("l4", BIDDING_LAW, "Luật Đấu thầu 2023", date(2024, 1, 1)))
    return store


def server() -> ToolServer:
    return law_server(index())


def modern(method: str, params: dict[str, Any] | None = None, **headers: str) -> tuple[dict[str, str], dict[str, Any]]:
    """A request of the newer form as a correct client sends it. headers replace the ones it would send."""
    params = (params or {}) | {"_meta": META}
    sent = {"mcp-protocol-version": MODERN, "mcp-method": method}
    if "name" in params:
        sent["mcp-name"] = params["name"]
    return sent | headers, {"jsonrpc": "2.0", "id": 7, "method": method, "params": params}


def older(method: str, params: dict[str, Any] | None = None) -> dict[str, Any]:
    return {"jsonrpc": "2.0", "id": 7, "method": method, "params": params or {}}


def states(result: Any) -> dict[str, str]:
    return {law["code"]: law["status"] for law in result["laws"]}


def test_the_client_of_the_gateway_lists_and_calls_the_tool() -> None:
    client = local_client(server())

    assert [tool.name for tool in client.list_tools(5)] == [LAW_VALIDITY]
    result = client.call_tool(LAW_VALIDITY, {"codes": [OLD_DECREE, DECREE, "1/2020/TT-BKHĐT", DECREE], "asOf": TODAY}, 5)

    # In the order asked, each code once.
    assert [law["code"] for law in result["laws"]] == [OLD_DECREE, DECREE, "1/2020/TT-BKHĐT"]
    assert states(result) == {OLD_DECREE: "NOT_IN_FORCE", DECREE: "IN_FORCE", "1/2020/TT-BKHĐT": "NOT_LOADED"}
    assert result["asOf"] == TODAY
    assert result["laws"][0] == {
        "code": OLD_DECREE, "title": "Nghị định cũ", "status": "NOT_IN_FORCE",
        "validFrom": "2014-08-15", "validTo": "2024-02-26",
    }
    assert result["laws"][2] | {"code": ""} == {
        "code": "", "title": "", "status": "NOT_LOADED", "validFrom": None, "validTo": None,
    }


@pytest.mark.parametrize(("day", "title"), [("2020-01-01", "Luật Đấu thầu 2013"), ("2026-01-01", "Luật Đấu thầu 2023")])
def test_of_two_documents_with_one_name_the_one_in_force_on_the_day_answers(day: str, title: str) -> None:
    result = local_client(server()).call_tool(LAW_VALIDITY, {"codes": [BIDDING_LAW], "asOf": day}, 5)

    assert result["laws"] == [result["laws"][0] | {"title": title, "status": "IN_FORCE"}]


def test_no_codes_is_an_empty_answer_and_the_store_is_not_read() -> None:
    class Unread(MemoryIndex):
        def laws(self, codes: set[str]) -> list[Law]:
            raise AssertionError("read")

    assert local_client(law_server(Unread())).call_tool(LAW_VALIDITY, {"codes": [], "asOf": TODAY}, 5) == {
        "asOf": TODAY, "laws": [],
    }


@pytest.mark.parametrize("arguments", [
    {"codes": [DECREE]},
    {"codes": [DECREE], "asOf": "hôm nay"},
    {"codes": DECREE, "asOf": TODAY},
    {"codes": [""], "asOf": TODAY},
    {"codes": [f"{number}/2024/NĐ-CP" for number in range(MAX_CODES + 1)], "asOf": TODAY},
])
def test_arguments_it_cannot_use_are_an_error_of_the_tool_that_quotes_no_value(arguments: dict[str, Any]) -> None:
    reply = server().handle(*modern("tools/call", {"name": LAW_VALIDITY, "arguments": arguments}))

    result = reply.message["result"]
    assert reply.status == 200 and result["isError"] and "structuredContent" not in result
    text = result["content"][0]["text"]
    assert text.startswith("Invalid arguments: ") and "hôm nay" not in text and "NĐ-CP" not in text
    with pytest.raises(ToolFailed):
        local_client(server()).call_tool(LAW_VALIDITY, arguments, 5)


def test_a_store_that_fails_is_an_error_of_the_tool_never_not_loaded(caplog: pytest.LogCaptureFixture) -> None:
    class Down(MemoryIndex):
        def laws(self, codes: set[str]) -> list[Law]:
            raise psycopg.OperationalError(REFUSED)

    down = law_server(Down())
    reply = down.handle(*modern("tools/call", {"name": LAW_VALIDITY, "arguments": {"codes": [DECREE], "asOf": TODAY}}))

    assert reply.message["result"] == {
        "content": [{"type": "text", "text": "The tool failed"}], "isError": True, "resultType": "complete",
    }
    assert "OperationalError" in caplog.text and "10.0.0.9" not in caplog.text
    gateway = McpGateway({LAWS_SERVER: local_client(down)}, lambda text: False)
    gateway.attach("legal", LAWS_SERVER, LAW_VALIDITY)
    assert gateway.call("legal", LAWS_SERVER, LAW_VALIDITY, {"codes": [DECREE], "asOf": TODAY}) == {"error": "TOOL_FAILED"}


def test_the_newer_form_marks_its_answers_and_describes_itself() -> None:
    listed = server().handle(*modern("tools/list")).message["result"]
    found = server().handle(*modern("server/discover")).message["result"]
    called = server().handle(*modern("tools/call", {"name": LAW_VALIDITY, "arguments": {"codes": [], "asOf": TODAY}}))

    assert (listed["resultType"], listed["ttlMs"], listed["cacheScope"]) == ("complete", 0, "private")
    tool = listed["tools"][0]
    assert set(tool) == {"name", "description", "inputSchema", "outputSchema"}
    assert set(tool["inputSchema"]["properties"]) == {"codes", "asOf"}
    assert found["supportedVersions"] == [MODERN] and found["capabilities"] == {"tools": {}}
    assert called.message["result"]["resultType"] == "complete"
    assert server().handle(*modern("ping")).message["result"] == {"resultType": "complete"}


def test_the_older_form_starts_with_initialize_and_needs_no_session() -> None:
    tools = server()

    started = tools.handle({}, older("initialize", {"protocolVersion": "2025-06-18", "capabilities": {}}))
    unknown = tools.handle({}, older("initialize", {"protocolVersion": "1999-01-01", "capabilities": {}}))
    noted = tools.handle({"mcp-protocol-version": "2025-06-18"}, {"jsonrpc": "2.0", "method": "notifications/initialized"})
    listed = tools.handle({"mcp-protocol-version": "2025-06-18"}, older("tools/list"))
    called = tools.handle({}, older("tools/call", {"name": LAW_VALIDITY, "arguments": {"codes": [DECREE], "asOf": TODAY}}))

    assert started.message["result"] == {
        "protocolVersion": "2025-06-18", "capabilities": {"tools": {}}, "serverInfo": {"name": "laws", "version": "1"},
    }
    # A version it does not know is answered with the newest it does, for the client to accept or leave.
    assert unknown.message["result"]["protocolVersion"] == LEGACY[0]
    assert (noted.status, noted.message) == (202, None)
    assert [tool["name"] for tool in listed.message["result"]["tools"]] == [LAW_VALIDITY]
    assert "resultType" not in listed.message["result"] and "resultType" not in called.message["result"]
    assert states(called.message["result"]["structuredContent"]) == {DECREE: "IN_FORCE"}
    assert tools.handle({}, older("ping")).message["result"] == {}


@pytest.mark.parametrize(("headers", "body", "status", "code"), [
    # The headers of the newer form must say what the body says.
    (*modern("tools/list", **{"mcp-method": "tools/call"}), 400, -32020),
    (*modern("tools/list", **{"mcp-protocol-version": "2025-06-18"}), 400, -32020),
    (*modern("tools/call", {"name": LAW_VALIDITY}, **{"mcp-name": "other"}), 400, -32020),
    ({"mcp-protocol-version": "2099-01-01"}, older("tools/list"), 400, -32600),
    ({}, older("resources/list"), 200, -32601),
    (*modern("initialize"), 200, -32601),
    ({}, older("tools/call", {"name": "delete_everything"}), 200, -32602),
    ({}, older("tools/call", {"name": ["law_validity"]}), 200, -32602),
    ({}, older("tools/call", {"name": LAW_VALIDITY, "arguments": [DECREE]}), 200, -32602),
    ({}, {"jsonrpc": "2.0", "id": 1, "method": "tools/list", "params": [1]}, 400, -32602),
    ({}, [older("tools/list")], 400, -32600),
    ({}, {"id": 1, "method": "tools/list"}, 400, -32600),
    ({}, "tools/list", 400, -32600),
])
def test_what_it_refuses(headers: dict[str, str], body: Any, status: int, code: int) -> None:
    reply = server().handle(headers, body)

    assert (reply.status, reply.message["error"]["code"]) == (status, code)


def test_a_version_of_the_newer_form_it_does_not_speak_is_answered_with_the_one_it_does() -> None:
    headers, body = modern("tools/list", **{"mcp-protocol-version": "2027-01-01"})
    body["params"]["_meta"] = META | {"io.modelcontextprotocol/protocolVersion": "2027-01-01"}

    error = server().handle(headers, body).message["error"]

    assert (error["code"], error["data"]) == (-32022, {"supported": [MODERN], "requested": "2027-01-01"})


def test_a_request_from_a_page_in_a_browser_is_refused() -> None:
    headers, body = modern("tools/list")

    reply = server().handle(headers | {"origin": "https://example.com"}, body)

    assert (reply.status, reply.message) == (403, None)


def test_over_http_another_mcp_client_gets_the_same_answers(client: TestClient) -> None:
    app.dependency_overrides[get_tool_servers] = lambda: {LAWS_SERVER: server()}
    headers, body = modern("tools/call", {"name": LAW_VALIDITY, "arguments": {"codes": [DECREE], "asOf": TODAY}})

    called = client.post("/mcp/laws", json=body, headers=headers)
    noted = client.post("/mcp/laws", json={"jsonrpc": "2.0", "method": "notifications/initialized"})
    mismatch = client.post("/mcp/laws", json=body, headers=headers | {"mcp-method": "tools/list"})

    assert called.status_code == 200 and states(called.json()["result"]["structuredContent"]) == {DECREE: "IN_FORCE"}
    assert (noted.status_code, noted.content) == (202, b"")
    assert (mismatch.status_code, mismatch.json()["error"]["code"]) == (400, -32020)
    assert client.post("/mcp/prices", json=body, headers=headers).status_code == 404
    assert client.post("/mcp/Laws!", json=body, headers=headers).status_code == 422
    assert client.get("/mcp/laws").status_code == 405
    assert client.post("/mcp/laws", content=b"{not json", headers={"content-type": "application/json"}).status_code == 422


def test_the_service_starts_with_the_law_server_and_reads_its_own_knowledge_base(client: TestClient) -> None:
    headers, body = modern("tools/call", {"name": LAW_VALIDITY, "arguments": {"codes": ["0/1900/NĐ-CP"], "asOf": TODAY}})

    called = client.post("/mcp/laws", json=body, headers=headers)

    assert states(called.json()["result"]["structuredContent"]) == {"0/1900/NĐ-CP": "NOT_LOADED"}


def test_the_gateway_is_there_with_only_the_servers_of_this_service() -> None:
    with open_gateway((), lambda text: False, {LAWS_SERVER: local_client(server())}) as gateway:
        gateway.attach("legal", LAWS_SERVER, LAW_VALIDITY)
        result = gateway.call("legal", LAWS_SERVER, LAW_VALIDITY, {"codes": [DECREE], "asOf": TODAY})

    assert states(result) == {DECREE: "IN_FORCE"}
    with open_gateway((), lambda text: False) as nothing:
        assert nothing is None


def test_an_operator_cannot_give_another_server_the_name_of_one_of_this_service() -> None:
    from app.config import McpServer

    with pytest.raises(RuntimeError, match="ANTOVA_MCP_SERVERS"), open_gateway(
        [McpServer(LAWS_SERVER, "http://elsewhere.test/mcp")], lambda text: False, {LAWS_SERVER: local_client(server())},
    ):
        pass
