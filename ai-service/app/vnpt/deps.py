"""Cách router nhận client VNPT, giống LlmDep."""

from typing import Annotated, TypeVar

from fastapi import Depends, Request

from app.errors import ExternalError
from app.vnpt.smartbot import SmartBot
from app.vnpt.smartreader import SmartReader
from app.vnpt.vnsocial import VnSocial

T = TypeVar("T")


def _require(client: T | None, name: str) -> T:
    if client is None:
        raise ExternalError(f"Chưa cấu hình {name}.")
    return client


def get_smartreader(request: Request) -> SmartReader:
    return _require(request.app.state.vnpt.smartreader, "VNPT SmartReader")


def get_smartbot(request: Request) -> SmartBot:
    return _require(request.app.state.vnpt.smartbot, "VNPT SmartBot")


def get_vnsocial(request: Request) -> VnSocial:
    return _require(request.app.state.vnpt.vnsocial, "VNPT vnSocial")


SmartReaderDep = Annotated[SmartReader, Depends(get_smartreader)]
SmartBotDep = Annotated[SmartBot, Depends(get_smartbot)]
VnSocialDep = Annotated[VnSocial, Depends(get_vnsocial)]
