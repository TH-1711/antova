"""An MCP server that lives in the test: no network. It speaks the newer form, the older one, or both."""

import json
from typing import Any

import httpx

TOOLS = [
    {"name": "tra_van_ban", "description": "Tra hiệu lực văn bản", "inputSchema": {"type": "object"}},
    {"name": "by_region", "inputSchema": {"type": "object", "properties": {
        "region": {"type": "string", "x-mcp-header": "Region"}}}},
]


class FakeMcpServer:
    """Remembers every request. era is "modern", "legacy" or "both". sse answers in an event stream."""

    def __init__(self, era: str = "modern", sse: bool = False, with_session: bool = True) -> None:
        self.era, self.sse, self.with_session = era, sse, with_session
        self.requests: list[tuple[dict[str, str], dict[str, Any]]] = []
        self.sessions: set[str] = set()
        self.tools = TOOLS
        self.results: dict[str, dict[str, Any]] = {
            "tra_van_ban": {"content": [{"type": "text", "text": "còn hiệu lực"}], "structuredContent": {"inForce": True}},
        }

    def transport(self) -> httpx.MockTransport:
        return httpx.MockTransport(self.handle)

    def methods(self) -> list[str]:
        return [body.get("method", "") for _, body in self.requests]

    def handle(self, request: httpx.Request) -> httpx.Response:
        body = json.loads(request.content)
        headers = {name.lower(): value for name, value in request.headers.items()}
        self.requests.append((headers, body))
        method = body.get("method")
        if method == "initialize":
            return self._initialize(body)
        if method == "notifications/initialized":
            return httpx.Response(202)
        modern = "_meta" in body.get("params", {})
        if modern and self.era == "legacy":
            return httpx.Response(400, json={"jsonrpc": "2.0", "id": None, "error": {"code": -32000, "message": "Bad Request: Missing session ID"}})
        if not modern:
            if self.era == "modern":
                return httpx.Response(404, json={"jsonrpc": "2.0", "id": body.get("id"), "error": {"code": -32601, "message": "Method not found"}})
            if self.with_session and headers.get("mcp-session-id") not in self.sessions:
                return httpx.Response(404, text="Session not found")
        return self._reply(body, self._result(body, modern))

    def _initialize(self, body: dict[str, Any]) -> httpx.Response:
        if self.era == "modern":
            return httpx.Response(404, json={"jsonrpc": "2.0", "id": body["id"], "error": {"code": -32601, "message": "Method not found"}})
        result = {"protocolVersion": "2025-06-18", "capabilities": {"tools": {}}, "serverInfo": {"name": "fake", "version": "1"}}
        response = self._reply(body, result)
        if self.with_session:
            session = f"s{len(self.sessions) + 1}"
            self.sessions.add(session)
            response.headers["Mcp-Session-Id"] = session
        return response

    def _result(self, body: dict[str, Any], modern: bool) -> dict[str, Any]:
        params = body.get("params", {})
        if body["method"] == "tools/list":
            result: dict[str, Any] = {"tools": self.tools}
        elif params.get("name") in self.results:
            result = dict(self.results[params["name"]])
        else:
            return {"__error__": {"code": -32602, "message": f"Unknown tool: {params.get('name')}"}}
        return result | ({"resultType": result.get("resultType", "complete")} if modern else {})

    def _reply(self, body: dict[str, Any], result: dict[str, Any]) -> httpx.Response:
        message: dict[str, Any] = {"jsonrpc": "2.0", "id": body["id"]}
        message |= {"error": result["__error__"]} if "__error__" in result else {"result": result}
        if not self.sse:
            return httpx.Response(200, json=message)
        note = {"jsonrpc": "2.0", "method": "notifications/progress", "params": {"progress": 1}}
        stream = f": keep-alive\n\ndata: {json.dumps(note)}\n\nevent: message\ndata: {json.dumps(message)}\n\n"
        return httpx.Response(200, content=stream.encode(), headers={"Content-Type": "text/event-stream"})
