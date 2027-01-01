"""Asks VNPT SmartBot. Used as a plain model: the pages travel in the prompt, not in the knowledge base of the bot."""

import json
import logging
import random
import time
import uuid
from collections.abc import Callable
from functools import partial
from typing import Any, TypeVar

import httpx
from pydantic import BaseModel

from app.config import SmartBotKeys
from app.core.labels import Destination
from app.core.text import text
from app.errors import ModelError, ModelTimeout
from app.llm import gateway
from app.llm.client import LlmCall, ignore_call
from app.llm.json_reply import ask_for_json

LOG = logging.getLogger(__name__)
T = TypeVar("T", bound=BaseModel)

BASE_URL = "https://assistant-stream.vnpt.vn"
# Measured on a real tender document: 100,000 characters were read in full, 120,000 gave a broken reply and no error.
MAX_PROMPT_CHARS = 90_000
# The bot matches this text against its scripted intents, so it never holds the words of the user.
TASK = "Trả về đúng một đối tượng JSON, bắt đầu bằng { và kết thúc bằng }."
# With the schema alone the bot mostly wrote "found: true" line by line. With this and the shape it kept to JSON.
JSON_ONLY = (
    "Chỉ viết một đối tượng JSON hợp lệ: ký tự đầu tiên là {, ký tự cuối cùng là }, "
    "tên trường và chữ đặt trong dấu ngoặc kép. Dạng: "
)
HINTS = {"string": '"..."', "array": "[...]"}
# card_data_info.status of a message that is still being written.
PARTIAL = 1
HTTP_ERRORS = {401: "SMARTBOT_BAD_KEY", 403: "SMARTBOT_BAD_KEY", 429: "SMARTBOT_BUSY"}
# Seconds to wait before the second and the third call.
PAUSES = (1, 2)
# A normal answer takes 3 to 14 seconds, so a call silent for this long is given up and tried again.
CALL_SECONDS = 20
CONNECT_SECONDS = 5
# With less time left than this, one more call would only use up quota.
MIN_CALL_SECONDS = 3


class SmartBotUnavailable(ModelError):
    """A problem that may pass, such as an overloaded server. Worth another call."""


class SmartBotLlm:
    """Fits the Llm protocol. The bot must have "Tính năng truyền Prompt trong API" switched on."""

    name = "smartbot"

    def __init__(
        self,
        keys: SmartBotKeys,
        seconds: float,
        transport: httpx.BaseTransport | None = None,
        on_call: Callable[[LlmCall], None] = ignore_call,
    ) -> None:
        """seconds is the limit of one ask, with every retry and pause in it."""
        self._seconds = seconds
        self._bot_id = keys.bot_id
        self._on_call = on_call
        self._http = httpx.Client(base_url=BASE_URL, transport=transport, headers={
            "Authorization": f"Bearer {keys.access_token}",
            "Token-id": keys.token_id,
            "Token-key": keys.token_key,
        })

    def close(self) -> None:
        self._http.close()

    def ask(self, instructions: str, data: BaseModel, output: type[T]) -> T:
        deadline = time.monotonic() + self._seconds
        return ask_for_json(partial(self._send, _shape(output), deadline), instructions, data, output, Destination.VNPT)

    def _send(self, shape: str, deadline: float, system: str, message: str) -> str:
        # Without its own advance_prompt the bot uses a default one, which refuses when its knowledge base is empty.
        prompt = f"Dữ liệu:\n{message}\n\n{JSON_ONLY}{shape}\n{{query}}"
        if len(system) + len(prompt) > MAX_PROMPT_CHARS:
            raise ModelError(text("SMARTBOT_TOO_LONG"))
        prompts = {"system_prompt": system, "advance_prompt": prompt}
        for pause in PAUSES:
            try:
                return self._converse(prompts, deadline)
            except (SmartBotUnavailable, ModelTimeout) as error:
                # Spread out, so that questions that failed together do not all come back together.
                wait = pause * random.uniform(0.8, 1.2)
                if deadline - time.monotonic() - wait < MIN_CALL_SECONDS:
                    raise
                LOG.warning("SmartBot is called again after %.1f seconds: %s", wait, type(error).__name__)
            time.sleep(wait)
        return self._converse(prompts, deadline)

    def _converse(self, prompts: dict[str, str], deadline: float) -> str:
        """One call. The error says whether another one is worth it. The gateway does not retry on top of this."""
        chars = sum(map(len, prompts.values()))
        return gateway.call(self.name, chars, partial(self._request, prompts, deadline))

    def _request(self, prompts: dict[str, str], deadline: float, meter: gateway.Meter, _: float | None) -> str:
        started = time.monotonic()
        # A new session for every call, so nothing from one company stays in the conversation of another.
        session = uuid.uuid4().hex
        body = self._post({
            "bot_id": self._bot_id,
            "sender_id": session,
            "session_id": session,
            "text": TASK,
            "input_channel": "api",
            "metadata": {"button_variables": []},
            "settings": prompts,
        }, max(min(CALL_SECONDS, deadline - started), 1))
        reply = _final_message(body)
        call = _measure(reply, time.monotonic() - started)
        meter.input_tokens, meter.output_tokens = call.input_tokens, call.output_tokens
        self._on_call(call)
        return "\n".join(str(card.get("text") or "") for card in reply["card_data"])

    def _post(self, body: dict[str, Any], seconds: float) -> str:
        try:
            timeout = httpx.Timeout(seconds, connect=min(CONNECT_SECONDS, seconds))
            response = self._http.post("/v1/conversation", json=body, timeout=timeout)
        except httpx.TimeoutException as error:
            raise ModelTimeout(text("MODEL_TOO_SLOW")) from error
        except httpx.HTTPError as error:
            raise SmartBotUnavailable(text("SMARTBOT_UNREACHABLE")) from error
        if not response.is_success:
            LOG.warning("SmartBot returned status %s", response.status_code)
            kind = SmartBotUnavailable if response.status_code == 429 or response.status_code >= 500 else ModelError
            raise kind(text(HTTP_ERRORS.get(response.status_code, "SMARTBOT_FAILED")))
        return response.text


def _shape(output: type[BaseModel]) -> str:
    """Such as {"found": ..., "answer": "...", "citations": [...]}. The full schema is in the system prompt."""
    fields = output.model_json_schema()["properties"]
    return "{" + ", ".join(f'"{name}": {HINTS.get(field.get("type"), "...")}' for name, field in fields.items()) + "}"


def _final_message(body: str) -> dict[str, Any]:
    """Every streamed message repeats the whole answer so far, so the last complete one is enough."""
    for line in reversed(body.splitlines()):
        message = _bot_message(line.removeprefix("data:"))
        if message and (message.get("card_data_info") or {}).get("status") != PARTIAL:
            return message
    LOG.warning("SmartBot returned no complete message")
    raise SmartBotUnavailable(text("SMARTBOT_NO_ANSWER"))


def _bot_message(line: str) -> dict[str, Any] | None:
    try:
        message = json.loads(line)["object"]["sb"]
        cards, info = message["card_data"], message.get("card_data_info") or {}
    except (ValueError, KeyError, TypeError, AttributeError):
        return None
    well_formed = isinstance(cards, list) and all(isinstance(card, dict) for card in cards) and isinstance(info, dict)
    return message if well_formed else None


def _measure(reply: dict[str, Any], seconds: float) -> LlmCall:
    usage = (reply.get("genai_usage") or {}).get("summary") or {}
    return LlmCall("smartbot", usage.get("prompt_tokens", 0), usage.get("completion_tokens", 0), round(seconds, 1))
