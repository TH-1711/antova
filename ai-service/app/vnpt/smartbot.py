"""VNPT SmartBot: gửi một câu tới bot và lấy bản trả lời cuối cùng."""

from dataclasses import dataclass
from typing import Any

from app.config import SmartBotKeys
from app.errors import ExternalError
from app.llm.masking import mask
from app.vnpt.transport import UNREADABLE, VnptHttp, idg_headers, parse_json

BASE_URL = "https://assistant-stream.vnpt.vn"
# card_data_info.status = 1 là bản tin chưa phải cuối.
PARTIAL = 1


@dataclass(frozen=True)
class BotReply:
    cards: list[dict[str, Any]]
    intent: str | None


class SmartBot:
    def __init__(self, keys: SmartBotKeys, http: VnptHttp) -> None:
        self._headers = idg_headers(keys.access_token, keys.token_id, keys.token_key)
        self._bot_id = keys.bot_id
        self._http = http

    def close(self) -> None:
        self._http.close()

    def converse(self, text: str, sender_id: str, session_id: str, system_prompt: str = "") -> BotReply:
        body: dict[str, Any] = {
            "bot_id": self._bot_id,
            "sender_id": sender_id,
            "session_id": session_id,
            "text": mask(text),
            "input_channel": "api",
            "metadata": {},
        }
        if system_prompt:
            # Chỉ có tác dụng khi bật "tri thức nâng cao" trong cài đặt của bot.
            body["settings"] = {"system_prompt": system_prompt}
        return _final_reply(self._http.text("POST", "/v1/conversation", headers=self._headers, json=body))


def _final_reply(text: str) -> BotReply:
    """Trả lời là một khối JSON, hoặc nhiều dòng "data:" khi bot stream."""
    chunks = [line[5:].strip() for line in text.splitlines() if line.startswith("data:")] or [text]
    for chunk in reversed(chunks):
        if not chunk.startswith("{"):
            continue
        answer = parse_json(chunk).get("object")
        sb = answer.get("sb") if isinstance(answer, dict) else None
        if not isinstance(sb, dict) or not isinstance(sb.get("card_data"), list):
            continue
        if (sb.get("card_data_info") or {}).get("status") != PARTIAL:
            return BotReply(sb["card_data"], sb.get("intent_name"))
    raise ExternalError(UNREADABLE)
