"""The only door to MCP servers. Agents attach tools to it; it decides whether a call goes out and what comes back.

A call never raises: a server that is down, slow or wrong gives the agent a result that says so, and the agent
writes without that tool. Arguments and results are never logged, only who called what and how it ended.
"""

import json
import logging
import time
from collections.abc import Callable, Iterator, Mapping, Sequence
from contextlib import contextmanager
from enum import StrEnum
from threading import Lock
from typing import Protocol

from pydantic import JsonValue

from app.config import McpServer
from app.mcp.client import McpClient, McpError, ToolFailed, ToolInfo

LOG = logging.getLogger(__name__)
CALL_SECONDS = 10.0
LIST_SECONDS = 5.0
# What a server offers is asked again after this long, so a tool added to it is found without a restart.
TOOLS_FRESH_SECONDS = 300.0
# Arguments are built from company data, results go into a prompt: both stay small.
MAX_ARGUMENT_CHARS = 4_000
MAX_RESULT_CHARS = 8_000


class ToolProblem(StrEnum):
    """Why a tool gave no result. The agent sees this in place of the result."""

    NOT_ATTACHED = "NOT_ATTACHED"
    ARGUMENTS_TOO_LARGE = "ARGUMENTS_TOO_LARGE"
    SERVER_FAILED = "SERVER_FAILED"
    TOOL_NOT_FOUND = "TOOL_NOT_FOUND"
    TOOL_FAILED = "TOOL_FAILED"
    RESULT_TOO_LARGE = "RESULT_TOO_LARGE"
    RESULT_HAS_INSTRUCTIONS = "RESULT_HAS_INSTRUCTIONS"


class Server(Protocol):
    def list_tools(self, seconds: float) -> list[ToolInfo]: ...

    def call_tool(self, name: str, arguments: Mapping[str, JsonValue], seconds: float) -> JsonValue: ...

    def close(self) -> None: ...


class McpGateway:
    """servers are fixed when the service starts. is_instruction tells text that gives orders to a model."""

    def __init__(self, servers: Mapping[str, Server], is_instruction: Callable[[str], bool]) -> None:
        self._servers = dict(servers)
        self._is_instruction = is_instruction
        self._attached: set[tuple[str, str, str]] = set()
        self._offered: dict[str, tuple[float, frozenset[str]]] = {}
        self._lock = Lock()

    def attach(self, agent: str, server: str, tool: str) -> None:
        """Lets this agent call this tool. Done once when the team is made, from what the agents declare."""
        if server not in self._servers:
            raise ValueError(f"{agent} attaches a tool of MCP server {server}, which is not configured")
        self._attached.add((agent, server, tool))

    def call(
        self, agent: str, server: str, tool: str, arguments: Mapping[str, JsonValue], seconds: float = CALL_SECONDS,
    ) -> JsonValue:
        """The result of the tool, or {"error": a ToolProblem}. seconds is how long the tool may take."""
        started = time.monotonic()
        try:
            result, outcome = self._call(agent, server, tool, arguments, seconds), "ok"
        except _Refused as refused:
            result, outcome = {"error": refused.problem.value}, refused.problem.value
        LOG.info("MCP %s/%s for %s: %s in %.1fs", server, tool, agent, outcome, time.monotonic() - started)
        return result

    def close(self) -> None:
        for server in self._servers.values():
            server.close()

    def _call(
        self, agent: str, server: str, tool: str, arguments: Mapping[str, JsonValue], seconds: float,
    ) -> JsonValue:
        if (agent, server, tool) not in self._attached:
            raise _Refused(ToolProblem.NOT_ATTACHED)
        if len(_as_text(dict(arguments))) > MAX_ARGUMENT_CHARS:
            raise _Refused(ToolProblem.ARGUMENTS_TOO_LARGE)
        try:
            if tool not in self._tools_of(server):
                raise _Refused(ToolProblem.TOOL_NOT_FOUND)
            result = self._servers[server].call_tool(tool, arguments, seconds)
        except ToolFailed:
            raise _Refused(ToolProblem.TOOL_FAILED) from None
        except McpError as error:
            LOG.warning("MCP server %s failed: %s", server, error)
            raise _Refused(ToolProblem.SERVER_FAILED) from None
        text = _as_text(result)
        if len(text) > MAX_RESULT_CHARS:
            raise _Refused(ToolProblem.RESULT_TOO_LARGE)
        if self._is_instruction(text):
            # The result goes into a prompt. Text that gives orders to a model is not passed on.
            raise _Refused(ToolProblem.RESULT_HAS_INSTRUCTIONS)
        return result

    def _tools_of(self, server: str) -> frozenset[str]:
        with self._lock:
            known = self._offered.get(server)
        if known and time.monotonic() - known[0] < TOOLS_FRESH_SECONDS:
            return known[1]
        names = frozenset(tool.name for tool in self._servers[server].list_tools(LIST_SECONDS))
        with self._lock:
            self._offered[server] = (time.monotonic(), names)
        return names


class _Refused(Exception):
    def __init__(self, problem: ToolProblem) -> None:
        super().__init__(problem.value)
        self.problem = problem


def _as_text(value: JsonValue) -> str:
    return value if isinstance(value, str) else json.dumps(value, ensure_ascii=False)


@contextmanager
def open_gateway(
    servers: Sequence[McpServer], is_instruction: Callable[[str], bool], local: Mapping[str, Server] | None = None,
) -> Iterator[McpGateway | None]:
    """local are servers inside this service, by name. None when there is no server at all: agents then have only
    their own tools."""
    clients: dict[str, Server] = dict(local or {})
    if clients.keys() & {server.name for server in servers}:
        raise RuntimeError("ANTOVA_MCP_SERVERS dùng một tên đã dành cho máy chủ MCP có sẵn trong dịch vụ này.")
    if not clients and not servers:
        yield None
        return
    clients |= {server.name: McpClient(server.url, server.token) for server in servers}
    gateway = McpGateway(clients, is_instruction)
    LOG.info("MCP servers: %s", ", ".join(clients))
    try:
        yield gateway
    finally:
        gateway.close()
