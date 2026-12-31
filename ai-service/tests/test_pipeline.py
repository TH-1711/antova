"""Chạy trọn luồng HSMT với mô hình giả."""

import json
from pathlib import Path
from typing import Any

import pytest

from app.config import read_env
from app.errors import ModelError
from app.llm.client import LlmCall
from app.pipeline import hsmt
from app.shared import Page

PAGES = [Page(page=n, text=f"Chương {name}. TIÊU ĐỀ\nBảo hành tối thiểu {n * 10} tháng cho sản phẩm.")
         for n, name in enumerate(("II", "III", "V"), 1)]


class PageLlm:
    """Mỗi phần trả một tiêu chí đúng với trang của nó. broken là trang bị lỗi."""

    def __init__(self, on_call: Any, broken: set[int], asked: list[int]) -> None:
        self.on_call, self.broken, self.asked = on_call, broken, asked

    def ask(self, instructions: str, data: Any, output: Any) -> Any:
        number = data.pages[0].page
        self.asked.append(number)
        if number in self.broken:
            raise ModelError("Dịch vụ AI đang gặp lỗi.")
        self.on_call(LlmCall("gia", 100, 10, 1.5))
        return output.model_validate({"criteria": [{
            "name": "Bảo hành", "group": "bao_hanh", "metric": "warranty_period", "op": ">=", "value": number * 10,
            "unit": "thang", "applies_to": [], "documents": [], "left_blank": False, "page": number,
            "quote": f"Bảo hành tối thiểu {number * 10} tháng",
        }]})


def test_rerun_only_asks_for_the_failed_section(tmp_path: Path) -> None:
    broken, asked = {3}, []
    make = lambda on_call: PageLlm(on_call, broken, asked)  # noqa: E731

    assert hsmt.run("a.pdf", PAGES, tmp_path, "gia", make) is False
    first = json.loads((tmp_path / "requirements.json").read_text(encoding="utf-8"))
    assert (first["complete"], len(first["requirements"])) == (False, 2)
    assert first["usage"] == {"calls": 2, "input_tokens": 200, "output_tokens": 20, "model_seconds": 3.0}
    assert "Chưa đọc được" in (tmp_path / "summary.md").read_text(encoding="utf-8")

    broken.clear()
    asked.clear()
    assert hsmt.run("a.pdf", PAGES, tmp_path, "gia", make) is True
    assert asked == [3]
    second = json.loads((tmp_path / "requirements.json").read_text(encoding="utf-8"))
    assert [item["value"] for item in second["requirements"]] == [10, 20, 30]
    assert len((tmp_path / "calls.jsonl").read_text(encoding="utf-8").splitlines()) == 3


def test_env_file_is_read_but_environment_wins(tmp_path: Path, monkeypatch: pytest.MonkeyPatch) -> None:
    (tmp_path / ".env").write_text("# chú thích\nA_KEY=tu-file\nB_KEY = 'x=y'\n", encoding="utf-8")
    monkeypatch.setenv("A_KEY", "tu-moi-truong")
    env = read_env(tmp_path / ".env")
    assert (env["A_KEY"], env["B_KEY"]) == ("tu-moi-truong", "x=y")
