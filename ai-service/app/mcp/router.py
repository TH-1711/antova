"""Where MCP clients outside this process reach the tool servers of this service. The gateway does not pass here."""

from collections.abc import Mapping
from typing import Annotated, Any

from fastapi import APIRouter, Body, Depends, HTTPException, Path, Request, Response
from fastapi.responses import JSONResponse

from app.mcp.server import ToolServer

router = APIRouter(prefix="/mcp", tags=["mcp"])
ServerName = Annotated[str, Path(pattern="^[a-z][a-z0-9_]*$", max_length=40)]


def get_tool_servers(request: Request) -> Mapping[str, ToolServer]:
    """The servers by name. Set by lifespan in main.py."""
    return request.app.state.tool_servers


ToolServersDep = Annotated[Mapping[str, ToolServer], Depends(get_tool_servers)]


@router.post("/{name}")
def answer(name: ServerName, request: Request, servers: ToolServersDep, body: Annotated[Any, Body()]) -> Response:
    """One JSON-RPC message in, one out. A stream to listen on is not offered, so GET is refused by the framework."""
    if name not in servers:
        raise HTTPException(404)
    reply = servers[name].handle(request.headers, body)
    return JSONResponse(reply.message, reply.status) if reply.message else Response(status_code=reply.status)
