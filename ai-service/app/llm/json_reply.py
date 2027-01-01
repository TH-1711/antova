"""Dặn và đọc JSON bằng lời, cho mô hình không ép được mẫu kết quả."""

import json
import logging
import re
from collections.abc import Callable
from typing import TypeVar

from pydantic import BaseModel, ValidationError

from app.core.labels import Destination
from app.errors import ModelError
from app.llm.client import GUARD
from app.llm.outbound import prepare

LOG = logging.getLogger(__name__)

T = TypeVar("T", bound=BaseModel)

_FENCE = re.compile(r"^```(?:json)?\s*|\s*```$")


class BadReply(Exception):
    """Trả lời sai mẫu. Lời báo chỉ nêu chỗ sai để dặn lại mô hình, không chép nội dung hồ sơ."""


def ask_for_json(
    send: Callable[[str, str], str], instructions: str, data: BaseModel, output: type[T], destination: Destination,
) -> T:
    """Sai mẫu thì dặn lại đúng một lần, vì đường này không ép được JSON như API.

    send nhận lời dặn và dữ liệu đã qua cửa gửi, trả về chữ của mô hình.
    """
    system = f"{GUARD}\n\n{instructions}\n\n{describe(output)}"
    message = prepare(data, destination)
    try:
        return parse(send(system, message), output)
    except BadReply as error:
        LOG.warning("Kết quả sai mẫu %s, hỏi lại: %s", output.__name__, error)
        system += f"\n\nLần trả lời trước sai mẫu ở: {error}. Trả lại toàn bộ kết quả đúng mẫu."
    try:
        return parse(send(system, message), output)
    except BadReply:
        raise ModelError("AI chưa trả được kết quả đúng mẫu. Vui lòng chạy lại.") from None


def describe(output: type[BaseModel]) -> str:
    schema = json.dumps(output.model_json_schema(), ensure_ascii=False)
    return (
        "Chỉ trả đúng một đối tượng JSON theo JSON Schema dưới đây, không kèm lời dẫn hay dấu ```. "
        f"Trường không có giá trị thì ghi null, không bỏ trường.\n{schema}"
    )


def parse(text: str, output: type[T]) -> T:
    body = _FENCE.sub("", text.strip())
    start, end = body.find("{"), body.rfind("}")
    if start < 0 or end < start:
        raise BadReply("không có đối tượng JSON nào.")
    try:
        return output.model_validate_json(body[start:end + 1])
    except ValidationError as error:
        places = [f"{'.'.join(map(str, item['loc'])) or 'JSON'}: {item['type']}" for item in error.errors()[:10]]
        raise BadReply("; ".join(places)) from None
