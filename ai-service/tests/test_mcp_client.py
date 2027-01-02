"""The MCP client against a server that lives in the test: both forms of the protocol, JSON and event streams."""

import threading
import time
from collections.abc import Iterator
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

import httpx
import pytest

from app.mcp.client import MODERN, McpClient, McpError, ToolFailed
from tests.mcp_server import FakeMcpServer

URL = "http://mcp.test/mcp"


def client_of(server: FakeMcpServer, token: str = "") -> McpClient:
    return McpClient(URL, token, transport=server.transport())


@pytest.mark.parametrize("sse", [False, True])
def test_the_newer_form_needs_no_handshake_and_names_itself_in_headers_and_body(sse: bool) -> None:
    server = FakeMcpServer("modern", sse=sse)
    client = client_of(server, token="t0ken")

    tools = client.list_tools(5)
    value = client.call_tool("tra_van_ban", {"code": "24/2024/NĐ-CP"}, 5)

    assert ([tool.name for tool in tools], value) == (["tra_van_ban"], {"inForce": True})
    assert server.methods() == ["tools/list", "tools/call"]
    headers, body = server.requests[1]
    assert (headers["mcp-protocol-version"], headers["mcp-method"], headers["mcp-name"]) == (MODERN, "tools/call", "tra_van_ban")
    assert headers["authorization"] == "Bearer t0ken" and "text/event-stream" in headers["accept"]
    assert body["params"]["_meta"]["io.modelcontextprotocol/protocolVersion"] == MODERN
    assert body["params"]["_meta"]["io.modelcontextprotocol/clientCapabilities"] == {}
    assert body["params"]["arguments"] == {"code": "24/2024/NĐ-CP"}
    assert "mcp-name" not in server.requests[0][0]


@pytest.mark.parametrize("sse", [False, True])
def test_a_server_of_the_older_form_gets_a_handshake_once_and_its_session_on_every_request(sse: bool) -> None:
    server = FakeMcpServer("legacy", sse=sse)
    client = client_of(server)

    client.list_tools(5)
    value = client.call_tool("tra_van_ban", {}, 5)

    assert value == {"inForce": True}
    assert server.methods() == ["tools/list", "initialize", "notifications/initialized", "tools/list", "tools/call"]
    for headers, body in server.requests[2:]:
        assert (headers["mcp-session-id"], headers["mcp-protocol-version"]) == ("s1", "2025-06-18")
        assert "_meta" not in body.get("params", {}) and "mcp-method" not in headers
    assert "id" not in server.requests[2][1]


def test_a_session_that_ended_on_the_server_is_opened_again_and_the_call_goes_through() -> None:
    server = FakeMcpServer("legacy")
    client = client_of(server)
    client.list_tools(5)
    server.sessions.clear()

    assert client.call_tool("tra_van_ban", {}, 5) == {"inForce": True}
    assert server.methods()[-4:] == ["tools/call", "initialize", "notifications/initialized", "tools/call"]


def test_a_server_of_the_older_form_without_sessions_works_too() -> None:
    server = FakeMcpServer("legacy", with_session=False)

    assert client_of(server).call_tool("tra_van_ban", {}, 5) == {"inForce": True}
    assert "mcp-session-id" not in server.requests[-1][0]


def test_a_tool_that_wants_arguments_in_headers_is_not_offered() -> None:
    assert [tool.name for tool in client_of(FakeMcpServer()).list_tools(5)] == ["tra_van_ban"]


def test_text_is_returned_when_the_tool_gives_no_structured_value() -> None:
    server = FakeMcpServer()
    server.results["tra_van_ban"] = {"content": [{"type": "text", "text": "dòng một"}, {"type": "image", "data": "x"},
                                                 {"type": "text", "text": "dòng hai"}]}

    assert client_of(server).call_tool("tra_van_ban", {}, 5) == "dòng một\ndòng hai"


@pytest.mark.parametrize(("text", "value"), [
    ('{"inForce": true, "title": "Nghị định"}', {"inForce": True, "title": "Nghị định"}),
    ("[1, 2]", [1, 2]),
    ("{chưa xong", "{chưa xong"),
    ("12", "12"),
])
def test_an_object_or_a_list_sent_as_json_text_comes_back_as_the_value_and_other_text_stays_text(
    text: str, value: object,
) -> None:
    server = FakeMcpServer()
    server.results["tra_van_ban"] = {"content": [{"type": "text", "text": text}]}

    assert client_of(server).call_tool("tra_van_ban", {}, 5) == value


@pytest.mark.parametrize(("result", "error"), [
    ({"content": [{"type": "text", "text": "hỏng"}], "isError": True}, ToolFailed),
    ({"resultType": "input_required", "inputRequests": {"a": {"method": "elicitation/create"}}}, McpError),
])
def test_a_tool_that_fails_or_asks_a_person_for_more_is_an_error(result: dict, error: type[Exception]) -> None:
    server = FakeMcpServer()
    server.results["tra_van_ban"] = result

    with pytest.raises(error):
        client_of(server).call_tool("tra_van_ban", {}, 5)


def test_an_unknown_tool_is_an_error_that_carries_the_code_and_not_the_words_of_the_server() -> None:
    with pytest.raises(McpError, match="^error -32602$"):
        client_of(FakeMcpServer()).call_tool("xoa_het", {}, 5)


@pytest.mark.parametrize("reply", [
    httpx.Response(500, text="<html>down</html>"),
    httpx.Response(200, text="not json"),
    httpx.Response(200, json={"jsonrpc": "2.0", "id": 1, "result": "a string"}),
    httpx.Response(400, json={"jsonrpc": "2.0", "id": 1, "error": {"code": -32020, "message": "HeaderMismatch"}}),
    httpx.Response(200, content=b"data: {\"jsonrpc\": \"2.0\", \"method\": \"notifications/progress\"}\n\n",
                   headers={"Content-Type": "text/event-stream"}),
])
def test_a_reply_that_cannot_be_used_is_an_error_and_never_a_value(reply: httpx.Response) -> None:
    client = McpClient(URL, transport=httpx.MockTransport(lambda request: reply))

    with pytest.raises(McpError):
        client.call_tool("tra_van_ban", {}, 5)


def test_a_header_error_of_the_newer_form_does_not_start_a_handshake() -> None:
    seen: list[str] = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request.headers.get("mcp-method", "handshake"))
        return httpx.Response(400, json={"jsonrpc": "2.0", "id": 1, "error": {"code": -32020, "message": "x"}})

    with pytest.raises(McpError):
        McpClient(URL, transport=httpx.MockTransport(handler)).list_tools(5)
    assert seen == ["tools/list"]


def test_a_slow_server_is_given_up_on_at_the_limit_for_the_whole_call() -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        time.sleep(0.6)
        return httpx.Response(200, json={"jsonrpc": "2.0", "id": 1, "result": {"tools": []}})

    started = time.monotonic()

    with pytest.raises(McpError, match="too slow"):
        McpClient(URL, transport=httpx.MockTransport(handler)).list_tools(0.1)
    assert time.monotonic() - started < 0.4


def test_a_tool_name_that_is_not_plain_ascii_goes_into_the_header_encoded() -> None:
    server = FakeMcpServer()
    server.results["tra cứu"] = {"content": [{"type": "text", "text": "ok"}]}

    client_of(server).call_tool("tra cứu", {}, 5)

    assert server.requests[-1][0]["mcp-name"] == "=?base64?dHJhIGPhu6l1?="


@pytest.fixture
def listening() -> Iterator[tuple[str, FakeMcpServer]]:
    """The same server behind a real socket on this machine, sending its event stream in pieces."""
    fake = FakeMcpServer("legacy", sse=True)

    class Handler(BaseHTTPRequestHandler):
        def do_POST(self) -> None:  # noqa: N802 - the name http.server looks for
            body = self.rfile.read(int(self.headers["Content-Length"]))
            reply = fake.handle(httpx.Request("POST", URL, headers=dict(self.headers), content=body))
            self.send_response(reply.status_code)
            for name in ("Content-Type", "Mcp-Session-Id"):
                if name in reply.headers:
                    self.send_header(name, reply.headers[name])
            self.end_headers()
            for piece in reply.content.splitlines(keepends=True):
                self.wfile.write(piece)
                self.wfile.flush()

        def log_message(self, *args: object) -> None:
            pass

    server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
    threading.Thread(target=server.serve_forever, daemon=True).start()
    yield f"http://127.0.0.1:{server.server_address[1]}/mcp", fake
    server.shutdown()
    server.server_close()


def test_over_a_real_socket_the_handshake_the_session_and_the_event_stream_all_work(
    listening: tuple[str, FakeMcpServer],
) -> None:
    url, fake = listening
    client = McpClient(url)

    assert [tool.name for tool in client.list_tools(5)] == ["tra_van_ban"]
    assert client.call_tool("tra_van_ban", {"code": "24/2024/NĐ-CP"}, 5) == {"inForce": True}
    assert fake.requests[-1][1]["params"]["arguments"] == {"code": "24/2024/NĐ-CP"}
    client.close()

