"""Dặn và đọc JSON bằng lời, cho mô hình không ép được mẫu kết quả."""

import json
import re
from typing import TypeVar

from pydantic import BaseModel, ValidationError

T = TypeVar("T", bound=BaseModel)

_FENCE = re.compile(r"^```(?:json)?\s*|\s*```$")


class BadReply(Exception):
    """Trả lời sai mẫu. Lời báo chỉ nêu chỗ sai để dặn lại mô hình, không chép nội dung hồ sơ."""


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
