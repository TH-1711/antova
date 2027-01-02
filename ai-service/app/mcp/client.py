"""Speaks the Model Context Protocol to one server over Streamable HTTP: lists its tools and calls one.

Two forms of the protocol are in use. Since revision 2026-07-28 every request stands alone. Before it, a client
first sends initialize and may be given a session. The newer form is tried first; a server that does not know it
is spoken to in the older form from then on.
"""

import base64
import json
import logging
import time
from collections.abc import Iterable, Mapping
from dataclasses import dataclass
from itertools import count
from threading import Lock
from typing import Any

import httpx
from pydantic import JsonValue

from app.core.deadline import TooSlow, run_within

LOG = logging.getLogger(__name__)
MODERN = "2026-07-28"
# The older revisions this client can speak, newest first.
LEGACY = ("2025-11-25", "2025-06-18", "2025-03-26")
CLIENT = {"name": "antova-ai-service", "version": "1"}
META = {
    "io.modelcontextprotocol/protocolVersion": MODERN,
    "io.modelcontextprotocol/clientInfo": CLIENT,
    # Empty: this client answers no questions of a server, so a tool that needs more input cannot be used.
    "io.modelcontextprotocol/clientCapabilities": {},
}
# Errors only a server of the newer form sends about our headers and capabilities. It understood the request,
# so the older form would not help.
NEWER_FORM_ERRORS = (-32020, -32021)
MAX_PAGES = 20
# A tool marked this way wants some arguments repeated in HTTP headers. Not done here, so such a tool is left out.
HEADER_PARAMETER = "x-mcp-header"
Message = dict[str, Any]


class McpError(Exception):
    """The server failed, was too slow, or sent something this client cannot use. Never shown to a user."""


class ToolFailed(McpError):
    """The tool ran and reported an error itself."""


@dataclass(frozen=True)
class ToolInfo:
    name: str
    description: str


@dataclass(frozen=True)
class _Session:
    """What the older form needs on every request after initialize."""

    headers: Mapping[str, str]
    has_id: bool


class McpClient:
    def __init__(self, url: str, token: str = "", transport: httpx.BaseTransport | None = None) -> None:
        headers = {"Accept": "application/json, text/event-stream", "Content-Type": "application/json"}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        self._client = httpx.Client(headers=headers, transport=transport)
        self._url = url
        self._session: _Session | None = None
        self._ids = count(1)
        self._lock = Lock()

    def list_tools(self, seconds: float) -> list[ToolInfo]:
        """The tools this client can call. seconds is the limit for all pages together."""
        deadline = time.monotonic() + seconds
        tools: list[ToolInfo] = []
        cursor: str | None = None
        for _ in range(MAX_PAGES):
            result = self._request("tools/list", {"cursor": cursor} if cursor else {}, deadline)
            tools += _usable(result.get("tools") or [])
            cursor = result.get("nextCursor")
            if not cursor:
                break
        return tools

    def call_tool(self, name: str, arguments: Mapping[str, JsonValue], seconds: float) -> JsonValue:
        """What the tool returned: its structured value when it gives one, else its text."""
        deadline = time.monotonic() + seconds
        return _value(self._request("tools/call", {"name": name, "arguments": dict(arguments)}, deadline, name))

    def close(self) -> None:
        self._client.close()

    def _request(self, method: str, params: Message, deadline: float, name: str = "") -> Message:
        try:
            return run_within(deadline - time.monotonic(), lambda: self._send(method, params, name, deadline))
        except TooSlow:
            raise McpError("too slow") from None
        except (httpx.HTTPError, KeyError, TypeError, ValueError) as error:
            # Never the text of an error: it comes from the server and may hold anything.
            raise McpError(type(error).__name__) from error

    def _send(self, method: str, params: Message, name: str, deadline: float) -> Message:
        if self._session is None:
            headers = {"MCP-Protocol-Version": MODERN, "Mcp-Method": method}
            if name:
                headers["Mcp-Name"] = _header_value(name)
            status, message, _ = self._post(headers, self._body(method, params | {"_meta": META}), deadline)
            if not _wants_older_form(status, message):
                return _result(status, message)
            self._start_session(deadline)
        return self._send_in_session(method, params, deadline)

    def _send_in_session(self, method: str, params: Message, deadline: float) -> Message:
        for attempt in (1, 2):
            session = self._session
            assert session is not None
            status, message, _ = self._post(session.headers, self._body(method, params), deadline)
            if status == 404 and session.has_id and attempt == 1:
                # The session ended on the server. A new one, then the same request once more.
                self._start_session(deadline, replacing=session)
                continue
            return _result(status, message)
        raise McpError("no session")

    def _start_session(self, deadline: float, replacing: _Session | None = None) -> None:
        with self._lock:
            if self._session is not replacing:
                # Another thread was faster.
                return
            asked = {"protocolVersion": LEGACY[0], "capabilities": {}, "clientInfo": CLIENT}
            status, message, replied = self._post({}, self._body("initialize", asked), deadline)
            version = _result(status, message).get("protocolVersion")
            if version not in LEGACY:
                raise McpError("unsupported protocol version")
            headers = {"MCP-Protocol-Version": version}
            if session_id := replied.get("mcp-session-id"):
                headers["Mcp-Session-Id"] = session_id
            done = {"jsonrpc": "2.0", "method": "notifications/initialized"}
            status, _, _ = self._post(headers, done, deadline)
            if status >= 400:
                raise McpError(f"HTTP {status}")
            self._session = _Session(headers, has_id="Mcp-Session-Id" in headers)

    def _body(self, method: str, params: Message) -> Message:
        return {"jsonrpc": "2.0", "id": next(self._ids), "method": method, "params": params}

    def _post(
        self, headers: Mapping[str, str], body: Message, deadline: float,
    ) -> tuple[int, Message | None, httpx.Headers]:
        """The status and the JSON-RPC message that answers body, read from JSON or from an event stream."""
        left = max(deadline - time.monotonic(), 0.1)
        with self._client.stream("POST", self._url, headers=dict(headers), json=body, timeout=left) as response:
            if "text/event-stream" in response.headers.get("content-type", ""):
                return response.status_code, _from_stream(response.iter_lines(), body.get("id")), response.headers
            return response.status_code, _json_or_none(response.read()), response.headers


def _wants_older_form(status: int, message: Message | None) -> bool:
    """A 400 that is not about our headers: the server did not understand a request without a session."""
    return status == 400 and _error_code(message) not in NEWER_FORM_ERRORS


def _error_code(message: Message | None) -> int | None:
    error = message.get("error") if isinstance(message, dict) else None
    return error.get("code") if isinstance(error, dict) else None


def _result(status: int, message: Message | None) -> Message:
    if not isinstance(message, dict) or status >= 400 and "error" not in message:
        raise McpError(f"HTTP {status}")
    if "error" in message:
        # The code only. The message is text of the server.
        raise McpError(f"error {_error_code(message)}")
    result = message["result"]
    if not isinstance(result, dict):
        raise McpError("result is not an object")
    if result.get("resultType", "complete") != "complete":
        # For example input_required: the tool wants an answer from a person, and no person is here.
        raise McpError("the server asked for more input")
    return result


def _value(result: Message) -> JsonValue:
    if result.get("isError"):
        raise ToolFailed("the tool reported an error")
    if "structuredContent" in result:
        return result["structuredContent"]
    text = "\n".join(item["text"] for item in result.get("content") or [] if item.get("type") == "text")
    # A server without an output schema sends an object or a list as JSON text. Given back as the value it is.
    parsed = _json_or_none(text.encode()) if text[:1] in ("{", "[") else None
    return parsed if parsed is not None else text


def _usable(listed: Iterable[Message]) -> list[ToolInfo]:
    tools = []
    for tool in listed:
        if HEADER_PARAMETER in json.dumps(tool.get("inputSchema") or {}):
            LOG.warning("MCP tool %s wants arguments in headers, which is not supported: left out", tool["name"])
            continue
        tools.append(ToolInfo(tool["name"], str(tool.get("description") or "")))
    return tools


def _from_stream(lines: Iterable[str], request_id: object) -> Message | None:
    """The message with our id. Progress notes and keep-alive lines before it are passed over."""
    data: list[str] = []
    for line in lines:
        if line.startswith("data:"):
            data.append(line[5:].lstrip())
        elif not line.strip() and data:
            message = _json_or_none("\n".join(data).encode())
            data = []
            if _answers(message, request_id):
                return message
    # A stream that ends without an empty line after its last event.
    last = _json_or_none("\n".join(data).encode()) if data else None
    return last if _answers(last, request_id) else None


def _answers(message: Message | None, request_id: object) -> bool:
    return isinstance(message, dict) and message.get("id") == request_id and bool(message.keys() & {"result", "error"})


def _json_or_none(raw: bytes) -> Any:
    try:
        return json.loads(raw) if raw.strip() else None
    except ValueError:
        return None


def _header_value(text: str) -> str:
    """Plain when it is safe as a header and cannot be taken for the encoded form, else base64 as the protocol says."""
    plain = all(0x20 <= ord(char) <= 0x7E for char in text) and text == text.strip()
    if plain and not (text.startswith("=?base64?") and text.endswith("?=")):
        return text
    return f"=?base64?{base64.b64encode(text.encode()).decode()}?="
