"""Nhớ câu trả lời của mô hình trên đĩa, để chạy lại sau lỗi không phải trả tiền lần nữa."""

import hashlib
import json
from pathlib import Path
from typing import TypeVar

from pydantic import BaseModel

from app.llm.client import Llm

T = TypeVar("T", bound=BaseModel)


class CachedLlm:
    """Khóa gồm mô hình, lời dặn, dữ liệu và mẫu kết quả. Đổi một trong bốn thì gọi lại."""

    def __init__(self, llm: Llm, model: str, folder: Path) -> None:
        self._llm = llm
        self._model = model
        self._folder = folder

    def ask(self, instructions: str, data: BaseModel, output: type[T]) -> T:
        schema = json.dumps(output.model_json_schema(), sort_keys=True)
        key = "\0".join([self._model, instructions, data.model_dump_json(), schema])
        path = self._folder / f"{hashlib.sha256(key.encode()).hexdigest()[:24]}.json"
        if path.exists():
            return output.model_validate_json(path.read_text(encoding="utf-8"))
        result = self._llm.ask(instructions, data, output)
        self._folder.mkdir(parents=True, exist_ok=True)
        # Ghi ra file tạm rồi đổi tên, để lần chạy bị ngắt không để lại file dở.
        draft = path.with_suffix(".tmp")
        draft.write_text(result.model_dump_json(by_alias=True), encoding="utf-8")
        draft.replace(path)
        return result
