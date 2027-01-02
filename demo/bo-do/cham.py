"""Chấm khả năng tìm chỗ lệch giữa bốn phần hồ sơ dự thầu.

Mỗi ca lấy bản sạch của một gói thầu rồi sửa một chỗ, nên biết trước chỗ lệch nằm ở câu nào của phần nào.
Tìm thấy nghĩa là một chỗ lệch được báo có đúng câu bị sửa, và đúng câu trái với nó ở một phần khác.
"""

import argparse
import json
import math
import re
import sys
import threading
import time
from collections import Counter
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime
from pathlib import Path
from typing import Any

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent))

import may_chu  # noqa: E402, F401  (thêm đường dẫn tới AI core)
import hop_doi  # noqa: E402
from app.errors import AiError  # noqa: E402

PARTS = ("legal", "people", "technical", "finance")
KINDS = {"so-trong-danh-muc": "Số có trong danh mục", "so-ngoai-danh-muc": "Số ngoài danh mục", "y": "Trái nhau về ý"}
WAYS = {"hop": "Họp đội", "mot-ai": "Một AI đọc cả bốn phần"}
Case = dict[str, Any]


def load_cases() -> list[Case]:
    """Dựng bốn phần của từng ca và kiểm đáp án. Ca viết sai thì dừng ngay, chưa gọi AI."""
    cases = json.loads((HERE / "cac-ca.json").read_text(encoding="utf-8"))
    for case in cases:
        drafts = {part: (HERE / "ban-sach" / f"{case['goi']}.{part}.txt").read_text(encoding="utf-8").strip() for part in PARTS}
        for edit in case["sua"]:
            if drafts[edit["phan"]].count(edit["cu"]) != 1:
                raise SystemExit(f"{case['ma']}: câu cần sửa phải có đúng một lần trong bản sạch: {edit['cu']}")
            drafts[edit["phan"]] = drafts[edit["phan"]].replace(edit["cu"], edit["moi"])
        for side in case["trai"]:
            if not sentences(drafts[side["phan"]], side["cau"]):
                raise SystemExit(f"{case['ma']}: đáp án không có trong bản nháp: {side['cau']}")
        if (case["loai"] == "sach") != (not case["trai"]):
            raise SystemExit(f"{case['ma']}: ca sạch không có đáp án, ca cài lỗi phải có.")
        case["drafts"] = drafts
    return cases


def sentences(draft: str, quote: str) -> set[int]:
    """Số thứ tự những câu của bản nháp có chứa, hoặc nằm trong, câu trích."""
    lines = [hop_doi.flat(line) for line in re.split(r"(?<=[.;])\s+|\n+", draft) if line.strip()]
    quote = hop_doi.flat(quote)
    return {i for i, line in enumerate(lines) if quote in line or line in quote}


def is_planted(case: Case, clash: dict[str, Any]) -> bool:
    def touches(side: dict[str, Any], answer: dict[str, Any]) -> bool:
        draft = case["drafts"][answer["phan"]]
        return side["agent"] == answer["phan"] and bool(sentences(draft, side["quote"]) & sentences(draft, answer["cau"]))

    if not case["trai"]:
        return False
    edited, *others = case["trai"]
    return (any(touches(side, edited) for side in clash["sides"])
            and any(touches(side, other) for side in clash["sides"] for other in others))


class Remember:
    """Trong một lượt, bốn phần giống hệt nhau giữa các ca chỉ hỏi AI một lần. Lượt sau hỏi lại từ đầu."""

    def __init__(self) -> None:
        self._answers: dict[str, Any] = {}
        self._locks: dict[str, threading.Lock] = {}
        self._guard = threading.Lock()
        self.calls = 0

    def ask(self, instructions: str, data: Any, output: type) -> Any:
        key = instructions + data.model_dump_json()
        with self._guard:
            lock = self._locks.setdefault(key, threading.Lock())
        with lock:
            if key not in self._answers:
                self.calls += 1
                llm = may_chu.smartbot.SmartBotLlm(may_chu.smartbot_keys(), may_chu.SMARTBOT_SECONDS, on_call=lambda call: None)
                self._answers[key] = llm.ask(instructions, data, output)
            return self._answers[key]


def run_case(case: Case, way: str, turn: int, memory: Remember) -> dict[str, Any]:
    result = {"ma": case["ma"], "lan": turn, "loi": None, "chinh_xac": False, "bao": []}
    try:
        if way == "hop":
            clashes = hop_doi.compare(lambda agent: memory.ask, case["drafts"], lambda kind, **data: None)
        else:
            clashes = hop_doi.find_meaning_clashes(memory.ask, case["drafts"], [])
    except AiError as error:
        return result | {"loi": f"{type(error).__name__}: {error}"}
    result["bao"] = [{"ten": clash["name"], "dung_cho": is_planted(case, clash),
                      "cac_ben": [[side["agent"], side["show"], side["quote"]] for side in clash["sides"]]} for clash in clashes]
    result["chinh_xac"] = any(item["dung_cho"] for item in result["bao"]) if case["trai"] else not clashes
    return result


def share(good: int, total: int) -> str:
    """Tỉ lệ kèm khoảng tin cậy 95% (Wilson)."""
    if not total:
        return "không có"
    z, p = 1.96, good / total
    middle, half = p + z * z / (2 * total), z * math.sqrt(p * (1 - p) / total + z * z / (4 * total * total))
    low, high = (max(0.0, (middle + sign * half) / (1 + z * z / total)) for sign in (-1, 1))
    return f"{good}/{total}  {p:4.0%}  (khoảng {low:.0%} đến {min(1.0, high):.0%})"


def majority(results: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """Một dòng cho mỗi ca: đúng khi đúng quá nửa số lượt. Các lượt của cùng một ca không phải là ca mới."""
    votes: dict[str, list[bool]] = {}
    for result in results:
        votes.setdefault(result["ma"], []).append(result["chinh_xac"])
    return [{"ma": code, "chinh_xac": sum(vote) * 2 > len(vote), "dung": sum(vote), "tong": len(vote)} for code, vote in votes.items()]


def print_scores(cases: dict[str, Case], results: list[dict[str, Any]], rows: list[dict[str, Any]]) -> None:
    def score(name: str, chosen: Any) -> None:
        picked = [row for row in rows if chosen(cases[row["ma"]])]
        if picked:
            print(f"  {name:<28}{share(sum(row['chinh_xac'] for row in picked), len(picked))}")

    print("\nTìm được chỗ lệch đã cài")
    score("Tất cả", lambda case: case["trai"])
    for kind, name in KINDS.items():
        score(name, lambda case, kind=kind: case["loai"] == kind)
    for tender in dict.fromkeys(case["goi"] for case in cases.values()):
        score(f"Gói {tender}", lambda case, tender=tender: case["trai"] and case["goi"] == tender)
    print("\nCa sạch không bị báo nhầm")
    score("Tất cả", lambda case: not case["trai"])
    reported = [item for result in results for item in result["bao"]]
    print("\nTrong các chỗ được báo, đúng chỗ đã cài")
    print(f"  {'Tất cả các lượt':<28}{share(sum(item['dung_cho'] for item in reported), len(reported))}")
    print("\nTheo nhóm ca")
    for group, name in (("chinh", "Dùng để chỉnh"), ("giu-kin", "Giữ kín")):
        score(name, lambda case, group=group: case["tap"] == group)
    broken = Counter(result["loi"] for result in results if result["loi"])
    if broken:
        print("\nAI không trả lời được, tính là sai:", dict(broken))


def print_wrong(cases: dict[str, Case], results: list[dict[str, Any]], rows: list[dict[str, Any]], show_all: bool) -> None:
    wrong = [row for row in rows if not row["chinh_xac"]]
    hidden = [row for row in wrong if cases[row["ma"]]["tap"] == "giu-kin" and not show_all]
    print("\nCa sai" + (f" (giấu {len(hidden)} ca giữ kín)" if hidden else ""))
    for row in wrong:
        if row in hidden:
            continue
        case = cases[row["ma"]]
        said = Counter(item["ten"] for result in results if result["ma"] == row["ma"] for item in result["bao"])
        print(f"  {row['ma']} {case['goi']}, {case['ten']}: đúng {row['dung']}/{row['tong']} lượt, đã báo: {', '.join(said) or 'không gì cả'}")


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--cach", choices=WAYS, default="hop", help="hop là họp đội, mot-ai là cách đối chứng")
    parser.add_argument("--lan", type=int, default=1, help="số lượt chạy mỗi ca, nên là số lẻ")
    parser.add_argument("--ca", nargs="*", help="chỉ chạy các ca này, ví dụ C01 C14")
    parser.add_argument("--xem-het", action="store_true", help="in cả ca sai trong nhóm giữ kín")
    parser.add_argument("--kiem", action="store_true", help="chỉ kiểm bộ ca, không gọi AI")
    options = parser.parse_args()
    cases = {case["ma"]: case for case in load_cases() if not options.ca or case["ma"] in options.ca}
    print(f"{len(cases)} ca hợp lệ: {sum(bool(case['trai']) for case in cases.values())} ca cài lỗi, "
          f"{sum(not case['trai'] for case in cases.values())} ca sạch")
    if options.kiem:
        return
    started = time.monotonic()
    memories = [Remember() for _ in range(options.lan)]
    with ThreadPoolExecutor(10) as pool:
        jobs = [pool.submit(run_case, case, options.cach, turn, memories[turn]) for turn in range(options.lan) for case in cases.values()]
        results = [job.result() for job in jobs]
    seconds = round(time.monotonic() - started)
    print(f"{WAYS[options.cach]}, SmartBot, {options.lan} lượt, {sum(memory.calls for memory in memories)} lần gọi AI, {seconds} giây")
    rows = majority(results)
    print_scores(cases, results, rows)
    print_wrong(cases, results, rows, options.xem_het)
    folder = HERE / "ket-qua"
    folder.mkdir(exist_ok=True)
    path = folder / f"{datetime.now():%y%m%d-%H%M%S}-{options.cach}.json"
    path.write_text(json.dumps({"cach": options.cach, "lan": options.lan, "giay": seconds, "ket_qua": results},
                               ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"\nChi tiết: {path.relative_to(HERE.parent)}")


if __name__ == "__main__":
    main()
