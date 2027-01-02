"""Serves tools of this service over the Model Context Protocol, to the gateway and to any other MCP client.

Both forms of the protocol are answered, see client.py. Nothing is remembered between requests: no session, one
JSON answer for each request, tools only.
"""

import json
import logging
from collections.abc import Callable, Mapping, Sequence
from dataclasses import dataclass
from traceback import format_tb
from typing import Any

import httpx
from pydantic import JsonValue

from app.mcp.client import LEGACY, MODERN, McpClient

LOG = logging.getLogger(__name__)
PROTOCOL_KEY = "io.modelcontextprotocol/protocolVersion"
CAPABILITIES_KEY = "io.modelcontextprotocol/clientCapabilities"
INVALID_REQUEST, METHOD_NOT_FOUND, INVALID_PARAMS = -32600, -32601, -32602
HEADER_MISMATCH, UNSUPPORTED_VERSION = -32020, -32022
CAPABILITIES = {"tools": {}}
Message = dict[str, Any]


class BadArguments(Exception):
    """What a tool raises for arguments it cannot use. The text goes back to the caller, so it quotes nothing."""


@dataclass(frozen=True)
class ServedTool:
    """run takes the arguments as sent and gives an object, or raises BadArguments."""

    name: str
    description: str
    input_schema: Mapping[str, JsonValue]
    output_schema: Mapping[str, JsonValue]
    run: Callable[[Mapping[str, JsonValue]], Mapping[str, JsonValue]]


@dataclass(frozen=True)
class Reply:
    """An HTTP status and the JSON-RPC message to send with it, if any."""

    status: int
    message: Message | None = None


class _Fault(Exception):
    def __init__(self, code: int, text: str, status: int = 200, data: Message | None = None) -> None:
        super().__init__(text)
        self.code, self.text, self.status, self.data = code, text, status, data


class ToolServer:
    def __init__(self, name: str, tools: Sequence[ServedTool]) -> None:
        self._info = {"name": name, "version": "1"}
        self._tools = {tool.name: tool for tool in tools}

    def handle(self, headers: Mapping[str, str], body: object) -> Reply:
        """headers are keyed in lower case. body is the decoded JSON of one POST."""
        if "origin" in headers:
            # Only a page in a browser sends this. Other services call this server, pages never do.
            return Reply(403)
        if not isinstance(body, dict) or body.get("jsonrpc") != "2.0" or not isinstance(body.get("method"), str):
            return Reply(400, _error(None, INVALID_REQUEST, "Invalid Request"))
        if "id" not in body:
            # A notification, such as notifications/initialized. Nothing to answer.
            return Reply(202)
        try:
            return Reply(200, {"jsonrpc": "2.0", "id": body["id"], "result": self._result(headers, body)})
        except _Fault as fault:
            return Reply(fault.status, _error(body["id"], fault.code, fault.text, fault.data))

    def _result(self, headers: Mapping[str, str], body: Message) -> Message:
        params = body.get("params") or {}
        if not isinstance(params, dict):
            raise _Fault(INVALID_PARAMS, "params must be an object", 400)
        method = body["method"]
        if not isinstance(params.get("_meta"), dict) or PROTOCOL_KEY not in params["_meta"]:
            return self._older_form(headers, method, params)
        _check_envelope(headers, method, params)
        if method == "server/discover":
            return _fresh({"supportedVersions": [MODERN], "capabilities": CAPABILITIES})
        result = self._shared(method, params)
        return _fresh(result) if method == "tools/list" else result | {"resultType": "complete"}

    def _older_form(self, headers: Mapping[str, str], method: str, params: Message) -> Message:
        if method == "initialize":
            asked = params.get("protocolVersion")
            version = asked if asked in LEGACY else LEGACY[0]
            return {"protocolVersion": version, "capabilities": CAPABILITIES, "serverInfo": self._info}
        if headers.get("mcp-protocol-version", LEGACY[0]) not in LEGACY:
            # Also a request of the newer form that lost its envelope: the caller is told to start over.
            raise _Fault(INVALID_REQUEST, "Unsupported protocol version", 400)
        return self._shared(method, params)

    def _shared(self, method: str, params: Message) -> Message:
        if method == "ping":
            return {}
        if method == "tools/list":
            return {"tools": [_listed(tool) for tool in self._tools.values()]}
        if method == "tools/call":
            return self._call(params)
        raise _Fault(METHOD_NOT_FOUND, "Method not found")

    def _call(self, params: Message) -> Message:
        name, arguments = params.get("name"), params.get("arguments") or {}
        tool = self._tools.get(name) if isinstance(name, str) else None
        if tool is None or not isinstance(arguments, dict):
            raise _Fault(INVALID_PARAMS, "Unknown tool" if tool is None else "arguments must be an object")
        try:
            value = dict(tool.run(arguments))
        except BadArguments as error:
            return _tool_error(str(error))
        except Exception as error:
            # The edge of a tool: its failure is the caller's result, not the end of the request. No message,
            # it may quote what was asked. The type and the lines of code are enough to find the bug.
            LOG.error("MCP tool %s failed with %s\n%s", tool.name, type(error).__name__,
                      "".join(format_tb(error.__traceback__)))
            return _tool_error("The tool failed")
        # The text repeats the value for a client that reads only text.
        text = json.dumps(value, ensure_ascii=False)
        return {"content": [{"type": "text", "text": text}], "structuredContent": value, "isError": False}


class _InProcess(httpx.BaseTransport):
    """Hands each request straight to a server of this service: the same messages, no socket."""

    def __init__(self, server: ToolServer) -> None:
        self._server = server

    def handle_request(self, request: httpx.Request) -> httpx.Response:
        headers = {name.lower(): value for name, value in request.headers.items()}
        reply = self._server.handle(headers, json.loads(request.read()))
        return httpx.Response(reply.status, json=reply.message) if reply.message else httpx.Response(reply.status)


def local_client(server: ToolServer) -> McpClient:
    """A client of a server in this same process, for the gateway."""
    return McpClient("http://in-process/mcp", transport=_InProcess(server))


def _check_envelope(headers: Mapping[str, str], method: str, params: Message) -> None:
    """A request of the newer form names its version, method and tool in the headers too. They must agree."""
    meta = params["_meta"]
    if CAPABILITIES_KEY not in meta:
        raise _Fault(INVALID_PARAMS, "params._meta is missing the client capabilities", 400)
    version = meta[PROTOCOL_KEY]
    agree = headers.get("mcp-protocol-version") == version and headers.get("mcp-method") == method
    # The name of a tool of this service is plain letters, so it is never sent encoded.
    if not agree or method == "tools/call" and headers.get("mcp-name") != params.get("name"):
        raise _Fault(HEADER_MISMATCH, "The headers do not match the request", 400)
    if version != MODERN:
        raise _Fault(UNSUPPORTED_VERSION, "Unsupported protocol version", 400,
                     {"supported": [MODERN], "requested": version})


def _fresh(result: Message) -> Message:
    """What the newer form asks of an answer a client could keep: here it must ask again every time."""
    return result | {"resultType": "complete", "ttlMs": 0, "cacheScope": "private"}


def _listed(tool: ServedTool) -> Message:
    return {"name": tool.name, "description": tool.description, "inputSchema": dict(tool.input_schema),
            "outputSchema": dict(tool.output_schema)}


def _tool_error(text: str) -> Message:
    return {"content": [{"type": "text", "text": text}], "isError": True}


def _error(request_id: object, code: int, text: str, data: Message | None = None) -> Message:
    error = {"code": code, "message": text} | ({"data": data} if data else {})
    return {"jsonrpc": "2.0", "id": request_id, "error": error}
