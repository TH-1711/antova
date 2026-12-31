"""Tạo client VNPT một lần khi khởi động, đóng khi tắt."""

from dataclasses import dataclass

import httpx

from app.config import VnptSettings
from app.vnpt import smartbot, smartreader, vnsocial
from app.vnpt.smartbot import SmartBot
from app.vnpt.smartreader import SmartReader
from app.vnpt.transport import VnptHttp
from app.vnpt.vnsocial import VnSocial


@dataclass(frozen=True)
class VnptClients:
    """None nghĩa là chưa cấu hình, hoặc đang chạy chế độ mock."""

    smartreader: SmartReader | None = None
    smartbot: SmartBot | None = None
    vnsocial: VnSocial | None = None

    def close(self) -> None:
        for client in (self.smartreader, self.smartbot, self.vnsocial):
            if client:
                client.close()


def create_vnpt_clients(settings: VnptSettings, transport: httpx.BaseTransport | None = None) -> VnptClients:
    reader, bot, social = settings.smartreader, settings.smartbot, settings.vnsocial
    return VnptClients(
        smartreader=SmartReader(reader, VnptHttp(smartreader.BASE_URL, transport)) if reader else None,
        smartbot=SmartBot(bot, VnptHttp(smartbot.BASE_URL, transport)) if bot else None,
        vnsocial=VnSocial(social, VnptHttp(vnsocial.BASE_URL, transport)) if social else None,
    )
