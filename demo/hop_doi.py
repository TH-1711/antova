"""Vòng họp của đội agent: dán con số lên bảng chung, code tìm số lệch, thư ký AI tìm ý lệch, các bên đưa bằng chứng,
code hoặc người dùng chốt.

AI chỉ đọc và trích. So số, soát câu trích và quyết ai đúng đều là code. Chỉ một vòng: tranh luận nhiều vòng dễ làm
agent bỏ câu đúng để theo câu nghe thuyết phục.
"""

import re
from collections.abc import Callable, Collection
from concurrent.futures import ThreadPoolExecutor
from typing import Any, ClassVar

from app.core.labels import Label, Purpose
from app.shared import ApiModel, Capability

Ask = Callable[[str, Any, type], Any]
NUMBER = r"\d+(?:[.,]\d{3})+(?!\d)|\d+(?:[.,]\d+)?"
NAMES = {"legal": "Pháp chế", "people": "Nhân sự", "technical": "Kỹ thuật", "finance": "Tài chính"}
MONEY = {"vnd": 1, "đồng": 1, "nghìn": 1e3, "triệu": 1e6, "tỷ": 1e9, "tỉ": 1e9}
MONTHS = {"tháng": 1, "năm": 12}
DAYS = {"ngày": 1, "tuần": 7}
# Mục: (tên hiện cho người xem, cách nhận ra, đơn vị hợp lệ và hệ số quy về đơn vị nhỏ nhất, chữ đơn vị khi hiện).
TOPICS: dict[str, tuple[str, str, dict[str, float], str]] = {
    "tien_do": ("Thời gian thực hiện gói thầu", "số ngày để giao, lắp đặt, nghiệm thu, bàn giao toàn bộ, kể cả khi chỉ nhắc trong bảng tiến độ gửi kèm", DAYS, "ngày"),
    "bao_hanh_router": ("Bảo hành router", "thời gian bảo hành router", MONTHS, "tháng"),
    "so_router": ("Số lượng router", "số router sẽ giao", {"bộ router": 1, "router": 1, "bộ": 1}, "router"),
    "so_sim": ("Số lượng SIM", "số SIM Data sẽ giao", {"sim": 1}, "SIM"),
    "so_ban_quyen": ("Số bản quyền phần mềm", "số bản quyền hoặc key phần mềm quản lý", {"bản quyền": 1, "key": 1}, "bản quyền"),
    "thoi_han_sim": ("Thời hạn dịch vụ SIM", "thời gian dùng dịch vụ SIM Data", MONTHS, "tháng"),
    "hieu_luc_hsdt": ("Hiệu lực hồ sơ dự thầu", "số ngày hồ sơ dự thầu có hiệu lực", DAYS, "ngày"),
    "hieu_luc_bao_lanh": ("Hiệu lực bảo lãnh dự thầu", "số ngày thư bảo lãnh, bảo đảm dự thầu có hiệu lực", DAYS, "ngày"),
    "gia_tri_bao_lanh": ("Giá trị bảo lãnh dự thầu", "số tiền bảo lãnh, bảo đảm dự thầu", MONEY, "đồng"),
    "so_ky_thuat_vien": ("Số kỹ thuật viên lắp đặt", "số kỹ thuật viên lắp đặt, kể cả khi ghi là ứng viên cho vị trí này", {"kỹ thuật viên": 1, "ứng viên": 1, "công nhân": 1, "người": 1}, "người"),
    "so_xe": ("Số xe đi lắp đặt", "số xe phục vụ lắp đặt", {"xe": 1}, "xe"),
    "gia_tri_hop_dong": ("Giá trị hợp đồng tương tự", "giá trị hợp đồng thiết bị mạng công ty đã làm", MONEY, "đồng"),
}
# Câu chứa số phải nhắc tới đúng thứ này. Mô hình hay gán số của mục khác, như lấy "APEC 2027" làm số người.
MENTIONS = {
    "tien_do": r"tiến độ|giao|hoàn thành|thực hiện|triển khai",
    "bao_hanh_router": r"bảo hành",
    "so_router": r"router",
    "so_sim": r"sim",
    "so_ban_quyen": r"bản quyền|key",
    "thoi_han_sim": r"sim",
    "hieu_luc_hsdt": r"hồ sơ dự thầu|hsdt",
    "hieu_luc_bao_lanh": r"bảo lãnh|bảo đảm",
    "gia_tri_bao_lanh": r"bảo lãnh|bảo đảm",
    "so_ky_thuat_vien": r"kỹ thuật viên|công nhân",
    "so_xe": r"xe",
    "gia_tri_hop_dong": r"hợp đồng",
}
POST = """Đọc draft, một phần của hồ sơ dự thầu, và chép các con số mà CÔNG TY cam kết hoặc khẳng định về mình lên bảng chung.

Chỉ lấy các mục sau, không có thì bỏ qua:
%s

Cách ghi:
- topic: đúng mã ở đầu dòng.
- value: con số, chỉ gồm chữ số. 01 năm ghi 1. 115.000.000 VND ghi 115000000.
- unit: chữ đơn vị đứng ngay sau con số trong draft, như ngày, tháng, năm, VND, người.
- quote: chép liền mạch từ draft đoạn ngắn có con số đó, dưới 200 ký tự, không dùng dấu ba chấm.
- Không lấy mức mà hồ sơ mời thầu đòi (tối thiểu, tối đa, không quá, ≥, ≤), trừ khi draft không ghi con số nào khác cho mục đó.
- Không lấy chỗ ghi [Cần bổ sung ...]. Không suy ra số không được viết.
"""
SECRETARY = """Bốn trường là bốn phần của cùng một hồ sơ dự thầu, do bốn người soạn riêng. Tìm chỗ hai phần nói trái nhau về cùng một điều của công ty.

- topic: tên ngắn của điều đó, dưới 10 từ.
- first_quote và second_quote: chép liền mạch từ hai phần khác nhau, mỗi câu dưới 200 ký tự, không dùng dấu ba chấm.
- Phần này nói còn phần kia không nhắc tới thì không phải là trái nhau.
- Cùng giá trị viết khác cách (12 tháng và 01 năm) không phải là trái nhau. Mức hồ sơ mời thầu đòi khác với mức công ty cam kết cũng không phải.
- Không có chỗ nào trái nhau thì trả conflicts rỗng.
"""
DEFEND = """Bạn là agent {me} trong đội soạn hồ sơ dự thầu. Ở mục "{topic}", bản nháp của bạn ghi {mine}, còn {others}.

facts là giấy tờ và dữ liệu công ty mà bạn giữ. Tìm trong facts câu ghi đúng {thing} của bạn cho mục này.
- quote: chép liền mạch câu đó từ facts. Không có câu nào ghi {thing} của bạn thì để rỗng.
- say: nói với đồng đội trong một câu dưới 30 từ, xưng "tôi": {thing} của bạn lấy từ đâu, hoặc nhận là không có căn cứ. Gọi facts là "giấy tờ", không viết chữ facts.
Không nhường chỉ vì người khác ghi khác. Không giữ khi facts không có {thing} đó.
"""


class DraftInput(ApiModel):
    data_label: ClassVar[Label | None] = Label.COMPANY
    sent_for: ClassVar[Purpose | None] = Purpose.REVIEW

    draft: str


class Claim(ApiModel):
    topic: str
    value: float | None = None
    unit: str | None = None
    quote: str


class Claims(ApiModel):
    claims: list[Claim]


class FourDrafts(ApiModel):
    data_label: ClassVar[Label | None] = Label.COMPANY
    sent_for: ClassVar[Purpose | None] = Purpose.REVIEW

    legal: str
    people: str
    technical: str
    finance: str


class Conflict(ApiModel):
    topic: str
    first_quote: str
    second_quote: str


class Conflicts(ApiModel):
    conflicts: list[Conflict]


class DefendInput(ApiModel):
    data_label: ClassVar[Label | None] = Label.COMPANY
    sent_for: ClassVar[Purpose | None] = Purpose.REVIEW

    facts: list[Capability]


class Defence(ApiModel):
    quote: str | None = None
    say: str


def flat(text: str) -> str:
    return re.sub(r"\s+", " ", text).strip().lower()


def amounts(topic: str, quote: str) -> set[float]:
    """Mọi con số trong câu trích, quy về đơn vị nhỏ nhất của mục: 01 năm bằng 12 tháng, 1,2 tỷ đồng bằng 1.200.000.000."""
    units = TOPICS[topic][2]
    unit = "|".join(sorted(units, key=len, reverse=True))
    pattern = rf"(?<![\w.,])({NUMBER})\s*({unit})(?!\w)"
    return {to_number(number) * units[name] for number, name in re.findall(pattern, flat(quote))}


def to_number(text: str) -> float:
    """Dấu chấm và phẩy đứng trước đúng ba chữ số là dấu ngăn hàng nghìn."""
    if re.fullmatch(r"\d+(?:[.,]\d{3})+", text):
        return float(re.sub(r"[.,]", "", text))
    return float(text.replace(",", "."))


def show(topic: str, value: float) -> str:
    unit = TOPICS[topic][3]
    if unit == "tháng" and value % 12 == 0:
        return f"{int(value // 12):02d} năm"
    return f"{value:,.0f}".replace(",", ".") + f" {unit}"


def claimed_value(claim: Claim) -> float | None:
    """Con số phải đọc được từ câu trích. Mô hình có khi ghi 12 cho "01 năm", hay 1,2 cho "1,2 tỷ", nên nhận cả hai kiểu."""
    found = amounts(claim.topic, claim.quote)
    if claim.value is not None:
        found &= {claim.value * factor for factor in {1, *TOPICS[claim.topic][2].values()}}
    return found.pop() if len(found) == 1 else None


def on_topic(claim: Claim, draft: str) -> bool:
    """Câu trích có thật trong bản nháp, và câu chứa nó nói đúng về mục được gán."""
    quote = flat(claim.quote)
    if claim.topic not in TOPICS or not quote or quote not in flat(draft):
        return False
    sentences = [flat(line) for line in re.split(r"(?<=[.;])\s+|\n", draft)]
    around = [line for line in sentences if quote in line] or [quote]
    return any(re.search(MENTIONS[claim.topic], line) for line in around)


def post_claims(ask: Ask, draft: str, topics: Collection[str] = TOPICS) -> tuple[list[dict[str, Any]], int]:
    """Các con số đủ căn cứ trong bản nháp, và số dòng bị code bỏ vì trích sai."""
    kept: list[dict[str, Any]] = []
    prompt = POST % "\n".join(f"- {code}: {TOPICS[code][1]}" for code in TOPICS if code in topics)
    claims = [claim for claim in ask(prompt, DraftInput(draft=draft), Claims).claims if claim.topic in topics]
    return kept, _pin(claims, draft, kept)


def missing_topics(board: dict[str, list[dict[str, Any]]], agent: str) -> list[str]:
    """Mục đồng đội đã dán mà agent này chưa. Đọc cả bài thì mô hình hay sót, hỏi đích danh thì ít sót hơn."""
    mine = {item["topic"] for item in board[agent]}
    others = {item["topic"] for items in board.values() for item in items}
    return [topic for topic in TOPICS if topic in others - mine]


def _pin(claims: list[Claim], draft: str, kept: list[dict[str, Any]]) -> int:
    dropped = 0
    for claim in claims:
        value = claimed_value(claim) if on_topic(claim, draft) else None
        if value is None:
            dropped += 1
        elif not any(item["topic"] == claim.topic and item["value"] == value for item in kept):
            kept.append({"topic": claim.topic, "name": TOPICS[claim.topic][0], "value": value, "show": show(claim.topic, value), "quote": claim.quote})
    return dropped


def find_clashes(board: dict[str, list[dict[str, Any]]]) -> list[dict[str, Any]]:
    """Mục có từ hai con số khác nhau, kể cả khi một agent tự ghi hai số."""
    clashes = []
    for topic, (name, *_) in TOPICS.items():
        sides = [{"agent": agent, **{k: item[k] for k in ("value", "show", "quote")}}
                 for agent, items in board.items() for item in items if item["topic"] == topic]
        if len({side["value"] for side in sides}) > 1:
            clashes.append({"topic": topic, "name": name, "kind": "number", "sides": sides})
    return clashes


def find_meaning_clashes(ask: Ask, drafts: dict[str, str], numbers: list[dict[str, Any]]) -> list[dict[str, Any]]:
    """Chỗ lệch về ý mà bảng con số không thấy. Câu trích phải có thật ở hai bản nháp của hai agent khác nhau."""
    clashes: list[dict[str, Any]] = []
    for found in ask(SECRETARY, FourDrafts(**drafts), Conflicts).conflicts:
        quotes = (found.first_quote, found.second_quote)
        owners = [next((agent for agent, draft in drafts.items() if flat(quote) and flat(quote) in flat(draft)), None)
                  for quote in quotes]
        if None in owners or owners[0] == owners[1] or same_amount(*quotes) or on_board(numbers, quotes):
            continue
        sides = [{"agent": agent, "value": quote, "show": f"“{quote}”", "quote": quote}
                 for agent, quote in zip(owners, quotes, strict=True)]
        clashes.append({"topic": f"y{len(clashes) + 1}", "name": found.topic, "kind": "meaning", "sides": sides})
    return clashes


def same_amount(first: str, second: str) -> bool:
    """Hai câu ghi cùng một lượng, như 12 tháng và 01 năm."""
    return any(amounts(topic, first) and amounts(topic, first) == amounts(topic, second)
               for topic, (_, _, units, _) in TOPICS.items() if units in (DAYS, MONTHS, MONEY))


def on_board(clashes: list[dict[str, Any]], quotes: tuple[str, str]) -> bool:
    """Thư ký nêu lại chỗ lệch số mà bảng đã bắt được."""
    for clash in clashes:
        values = {side["value"] for side in clash["sides"]}
        first, second = (amounts(clash["topic"], quote) & values for quote in quotes)
        if first and second and first != second:
            return True
    return False


def defend(ask: Ask, clash: dict[str, Any], side: dict[str, Any], facts: list[Capability]) -> dict[str, Any]:
    others = ", ".join(f"{NAMES[s['agent']]} ghi {s['show']}" for s in clash["sides"] if s is not side)
    prompt = DEFEND.format(me=NAMES[side["agent"]], topic=clash["name"], thing="con số" if clash["kind"] == "number" else "điều", mine=side["show"], others=others)
    answer = ask(prompt, DefendInput(facts=facts), Defence)
    quote = answer.quote or ""
    source = next((fact.name for fact in facts if quote and flat(quote) in flat(fact.detail)), None)
    proved = source is not None and (clash["kind"] == "meaning" or side["value"] in amounts(clash["topic"], quote))
    return {**side, "say": answer.say, "proof": quote if proved else None, "source": source if proved else None}


def verdict(clash: dict[str, Any]) -> float | None:
    """Chỉ một con số có bằng chứng thì chốt số đó. Còn lại người dùng chọn, vì code không tự hiểu được chỗ lệch ý."""
    if clash["kind"] == "meaning":
        return None
    proved = {side["value"] for side in clash["sides"] if side["proof"]}
    return proved.pop() if len(proved) == 1 else None


def compare(ask_for: Callable[[str], Ask], drafts: dict[str, str], emit: Callable[..., None]) -> list[dict[str, Any]]:
    """Bốn agent dán số lên bảng, code so số, thư ký tìm ý trái nhau."""
    def post(agent: str) -> list[dict[str, Any]]:
        claims, dropped = post_claims(ask_for(agent), drafts[agent])
        emit("claims", agent=agent, claims=claims, dropped=dropped)
        return claims

    def answer(agent: str) -> list[dict[str, Any]]:
        asked = missing_topics(board, agent)
        claims, dropped = post_claims(ask_for(agent), drafts[agent], asked) if asked else ([], 0)
        if claims or dropped:
            emit("claims", agent=agent, claims=claims, dropped=dropped)
        return claims

    with ThreadPoolExecutor(4) as pool:
        board = dict(zip(drafts, pool.map(post, drafts), strict=True))
        more = dict(zip(drafts, pool.map(answer, drafts), strict=True))
    board = {agent: board[agent] + more[agent] for agent in drafts}
    clashes = find_clashes(board)
    clashes += find_meaning_clashes(ask_for("secretary"), drafts, clashes)
    emit("clashes", clashes=clashes)
    return clashes


def argue(ask_for: Callable[[str], Ask], clashes: list[dict[str, Any]], facts: dict[str, list[Capability]],
          emit: Callable[..., None]) -> None:
    """Mỗi bên đưa bằng chứng một lần. Điền kết quả vào clashes; decided là None khi cần người dùng chọn."""
    with ThreadPoolExecutor(4) as pool:
        for clash in clashes:
            clash["sides"] = list(pool.map(
                lambda side, clash=clash: defend(ask_for(side["agent"]), clash, side, facts[side["agent"]]), clash["sides"]))
            settle(clash, verdict(clash))
            emit("argued", clash=clash)


def settle(clash: dict[str, Any], value: Any) -> None:
    clash["decided"] = value
    clash["decidedShow"] = next((side["show"] for side in clash["sides"] if side["value"] == value), None)


def changes(clashes: list[dict[str, Any]]) -> dict[str, list[dict[str, Any]]]:
    """Mỗi agent phải sửa những mục nào. Chỉ chủ bản nháp sửa bản nháp của mình."""
    todo: dict[str, list[dict[str, Any]]] = {}
    for clash in clashes:
        for side in clash["sides"]:
            if side["value"] != clash["decided"]:
                todo.setdefault(side["agent"], []).append(
                    {"name": clash["name"], "old": side["show"], "new": clash["decidedShow"], "source": side["source"]})
    return todo
