"""Đổi model Pydantic thành JSON Schema mà structured outputs chấp nhận."""

from typing import Any

from pydantic import BaseModel

# API không nhận các ràng buộc này. Pydantic vẫn kiểm tra chúng khi đọc kết quả.
UNSUPPORTED = {
    "minLength", "maxLength", "minItems", "maxItems", "minimum", "maximum",
    "exclusiveMinimum", "exclusiveMaximum", "default", "title",
}


def strict_schema(model: type[BaseModel]) -> dict[str, Any]:
    return _strict(model.model_json_schema())


def _strict(node: Any) -> Any:
    if isinstance(node, list):
        return [_strict(item) for item in node]
    if not isinstance(node, dict):
        return node
    result = {key: _strict(value) for key, value in node.items() if key not in UNSUPPORTED}
    if "properties" in node:
        # Tên trường có thể trùng tên ràng buộc, như "title", nên không lọc ở tầng này.
        result["properties"] = {name: _strict(value) for name, value in node["properties"].items()}
        result["required"] = list(node["properties"])
        result["additionalProperties"] = False
    return result
