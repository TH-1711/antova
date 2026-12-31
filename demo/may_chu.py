"""Máy chủ demo phần AI của ANTOVA. Gọi thẳng mã trong ai-service, không có dữ liệu diễn sẵn trong file này.

Câu trả lời của mô hình được nhớ ở thư mục nho/, nên trình bày lại thì nhanh, không cần mạng hay khóa.
Bật "Gọi AI mới" trên trang để bỏ qua phần đã nhớ. Code kiểm và code chấm luôn chạy thật.
"""

import json
import logging
import queue
import re
import sys
import threading
import time
import uuid
from collections import Counter
from collections.abc import AsyncIterator, Callable, Iterator
from concurrent.futures import ThreadPoolExecutor
from contextlib import asynccontextmanager
from functools import lru_cache
from pathlib import Path
from typing import Any

HERE = Path(__file__).resolve().parent
ROOT = HERE.parent
sys.path.insert(0, str(ROOT / "ai-service"))

from fastapi import FastAPI, HTTPException  # noqa: E402
from fastapi.responses import FileResponse, StreamingResponse  # noqa: E402
from langgraph.checkpoint.memory import InMemorySaver  # noqa: E402
from pydantic import BaseModel, model_validator  # noqa: E402

from app.agents import sdk  # noqa: E402
from app.agents.teams.bid_team import AGENTS  # noqa: E402
from app.errors import AiError  # noqa: E402
from app.etl.evidence import Evidence  # noqa: E402
from app.etl.tidy import tidy_pages  # noqa: E402
from app.llm.claude_cli import ClaudeCliLlm  # noqa: E402
from app.llm.client import LlmCall  # noqa: E402
from app.llm import smartbot  # noqa: E402
from app.config import SmartBotKeys, load_settings, read_env  # noqa: E402
from app.model.run import Answered, RunError, TaskState, TaskStatus, UserReply, Work  # noqa: E402
from app.model.score import FilePage  # noqa: E402
from app.pipeline import dossier  # noqa: E402
from app.pipeline.cache import CachedLlm  # noqa: E402
from app.errors import MissingDocument, ModelError, ModelTimeout  # noqa: E402
from app.etl.sections import split_plain, split_sections  # noqa: E402
from app.requirements.criteria import CriteriaOutput  # noqa: E402
from app.requirements.extraction import RetryOutput, extract_section  # noqa: E402
from app.requirements.merge import merge  # noqa: E402
from app.requirements.render import OPS, UNITS, number_text  # noqa: E402
from app.service.guardrail import check_draft, check_input  # noqa: E402
from app.service.worker import to_json  # noqa: E402
from app.shared import Capability  # noqa: E402

import hop_doi  # noqa: E402

CLAUDE = "claude-opus-5-6"
# Bản nháp dài hơn câu trả lời của TovaBot, nên chờ mỗi lượt lâu hơn mức 20 giây của dịch vụ.
smartbot.CALL_SECONDS = 90
SMARTBOT_SECONDS = 200
TENDER = {"code": "IB2600642489", "name": "Router 4G công nghiệp, SIM Data và phần mềm quản lý tập trung",
          "investor": "Công ty Điện lực An Giang", "category": "Hàng hóa"}
TENDER_FILES = ["IB2600642489.txt", "IB2600642489_Chuong_III.pdf", "IB2600642489_Chuong_V.pdf"]
FILE_LABELS = {"IB2600642489.txt": "Chương II", "IB2600642489_Chuong_III.pdf": "Chương III",
               "IB2600642489_Chuong_V.pdf": "Chương V"}
COMPANY_FILES = ["bao_lanh_IB2600642489.txt", "cam_ket_IB2600642489.txt", "dang_ky_doanh_nghiep.txt",
                 "don_du_thau_IB2600642489.txt"]
CACHE = HERE / "nho"
# Đủ để người xem đọc kịp khi phát lại. Không áp dụng khi AI đang trả lời thật.
REPLAY_PAUSE = 0.9

# Việc giao cho đội agent: vài yêu cầu tiêu biểu trong 179 yêu cầu, chọn theo (file, chữ trong câu trích).
AGENT_WORK = [
    ("IB2600642489.txt", r"hiệu lực của E-HSDT"),
    ("IB2600642489.txt", r"Giá trị bảo đảm dự thầu"),
    ("IB2600642489.txt", r"hiệu lực của bảo đảm dự thầu"),
    ("IB2600642489.txt", r"Tiến độ cung cấp hàng hóa"),
    ("IB2600642489_Chuong_III.pdf", r"201 router"),
    ("IB2600642489_Chuong_III.pdf", r"mới 100%"),
    ("IB2600642489_Chuong_III.pdf", r"tương thích với router|Số lượng key"),
    ("IB2600642489_Chuong_III.pdf", r"60 ngày"),
    ("IB2600642489_Chuong_III.pdf", r"nhân sự, phương tiện"),
    ("IB2600642489_Chuong_III.pdf", r"EVN đánh giá|EPC, EP"),
    ("IB2600642489_Chuong_V.pdf", r"Router.*01 năm"),
]
FACTS = json.loads((HERE / "nang-luc-mau.json").read_text(encoding="utf-8"))



@asynccontextmanager
async def lifespan(_: FastAPI) -> AsyncIterator[None]:
    """Đọc sẵn HSMT ở nền, để bước 2 và 3 không phải chờ nhận chữ trang scan."""
    threading.Thread(target=lambda: [tender_pages(name) for name in TENDER_FILES], daemon=True).start()
    yield


app = FastAPI(lifespan=lifespan)
# Hai lỗi SmartBot hay mắc khi trích. Chỉ là lời dặn thêm, cổng kiểm câu trích của AI core giữ nguyên.
SMARTBOT_NOTES = """
Nhắc lại, rất quan trọng:
- quote là một đoạn liền nhau có thật trên trang. Cấm dùng dấu ba chấm để nối hai đoạn. Câu dài thì chỉ chép đoạn có điều kiện.
  Sai: "Mục 5.2 ... Thời hạn giao hàng: 30 ngày". Đúng: "Thời hạn giao hàng: 30 ngày".
- unit chỉ được là một trong: VND, phan_tram, gio, ngay, thang, nam, nguoi, hop_dong, khac, hoặc null. Bộ, cái, SIM, key, mét, độ C đều ghi khac.
- op chỉ được là >=, <=, == hoặc null.
- HSMT ghi "nhỏ hơn", "lớn hơn", "<" hoặc ">" (không kèm dấu bằng) thì op, value, unit đều là null. Con số vẫn nằm trong quote.
""".rstrip()
VALID_OPS = {">=", "<=", "==", None}
VALID_UNITS = {"VND", "phan_tram", "gio", "ngay", "thang", "nam", "nguoi", "hop_dong", "khac", None}


def tidy_numbers(value: Any) -> Any:
    """Mẫu không có dấu < và >. Bỏ trống ba ô số thay vì đổi dấu, con số vẫn nằm trong câu trích. Đơn vị lạ là khac."""
    if isinstance(value, dict):
        if "fixes" in value:
            # Mô hình để trống tiêu chí nghĩa là không sửa được, câu cũ vẫn ở mục Cần người xem.
            value["fixes"] = [fix for fix in value["fixes"] or [] if fix.get("criterion")]
        for item in value.get("criteria") or [fix.get("criterion") for fix in value.get("fixes") or []]:
            if isinstance(item, dict):
                tidy_item(item)
    return value


def tidy_item(item: dict[str, Any]) -> None:
    if item.get("op") not in VALID_OPS:
        item.update(op=None, value=None, unit=None)
    if item.get("unit") not in VALID_UNITS:
        item["unit"] = "khac"


class SmartBotCriteria(CriteriaOutput):
    _tidy = model_validator(mode="before")(tidy_numbers)


class SmartBotFixes(RetryOutput):
    _tidy = model_validator(mode="before")(tidy_numbers)


SMARTBOT_OUTPUTS = {CriteriaOutput: SmartBotCriteria, RetryOutput: SmartBotFixes}
# Mỗi phần HSMT được thử lại chừng này lần khi mô hình trả sai mẫu.
PART_TRIES = 3
# SmartBot trả lời dài thì JSON bị đứt, nên đọc từng phần ngắn hơn. Claude giữ mức của AI core.
PART_CHARS = {"smartbot": 2_500, "claude": dossier.SECTION_CHARS}
Emit = Callable[..., None]
LOG = logging.getLogger("demo")


@lru_cache
def smartbot_keys() -> SmartBotKeys:
    """Khóa lấy từ các biến ANTOVA_VNPT_SMARTBOT_* trong .env ở thư mục gốc. Thiếu thì báo tên biến, không in giá trị."""
    keys = load_settings(read_env() | {"ANTOVA_AI_MODE": "mock", "ANTOVA_LLM_TOVABOT": "smartbot"}).smartbot
    assert keys is not None
    return keys


class LiveLlm:
    """Chỉ tìm khóa khi thật sự phải hỏi mô hình, nên phần đã nhớ phát lại được trên máy chưa có khóa."""

    def __init__(self, engine: str, on_call: Callable[[LlmCall], None]) -> None:
        self._engine = engine
        self._on_call = on_call

    def ask(self, instructions: str, data: BaseModel, output: type[Any]) -> Any:
        if self._engine == "smartbot":
            llm: Any = smartbot.SmartBotLlm(smartbot_keys(), SMARTBOT_SECONDS, on_call=self._on_call)
        else:
            llm = ClaudeCliLlm(CLAUDE, self._on_call)
        return llm.ask(instructions, data, output)


class TimedLlm:
    """Nhớ câu trả lời, và báo câu này là phát lại hay vừa được trả lời. Mỗi mô hình có bộ nhớ riêng."""

    def __init__(self, engine: str, fresh: bool,
                 report: Callable[[bool, float], None] = lambda live, seconds: None) -> None:
        if engine not in ("smartbot", "claude"):
            raise RuntimeError("Demo chỉ chạy bằng smartbot hoặc claude.")
        self.engine = engine
        folder = CACHE / engine
        self._folder = folder / f"moi-{uuid.uuid4().hex[:8]}" if fresh else folder
        self._report = report

    def ask(self, instructions: str, data: BaseModel, output: type[Any]) -> Any:
        if self.engine == "smartbot" and output in SMARTBOT_OUTPUTS:
            instructions, output = instructions + SMARTBOT_NOTES, SMARTBOT_OUTPUTS[output]
        calls: list[LlmCall] = []
        started = time.monotonic()
        name = CLAUDE if self.engine == "claude" else "smartbot"
        answer = CachedLlm(LiveLlm(self.engine, calls.append), name, self._folder).ask(instructions, data, output)
        self._report(bool(calls), time.monotonic() - started)
        return answer


class Paper(BaseModel):
    name: str
    text: str


class ScoreInput(BaseModel):
    papers: list[Paper]
    fresh: bool = False
    engine: str = "smartbot"


class ReplyInput(BaseModel):
    action: str
    version: int
    text: str = ""
    accept_problems: bool = False
    fresh: bool = False
    engine: str = "smartbot"


@lru_cache
def tender_pages(name: str) -> list[FilePage]:
    return dossier.read_file(ROOT / "seed" / "hsmt" / name)


def read_tender(name: str, llm: "TimedLlm",
                on_part: Callable[[str, list[Any] | None], None] = lambda label, items: None) -> list[Any]:
    """Phần nào hỏi đủ số lần mà vẫn hỏng thì bỏ qua và báo None cho on_part, để người xem biết là còn thiếu."""
    tidy = tidy_pages(list(tender_pages(name)))
    evidence = Evidence(tidy)

    def read(section: Any) -> list[Any]:
        items = None
        for _ in range(PART_TRIES):
            try:
                items = extract_section(llm, section.label, section.pages, evidence)
                break
            except (ModelError, ModelTimeout) as error:
                LOG.warning("%s, %s: %s", name, section.label, error)
        on_part(section.label, items)
        return items or []

    with ThreadPoolExecutor(6) as pool:
        return [item for part in pool.map(read, tender_parts(name, tidy, llm.engine)) for item in part]


def tender_parts(name: str, pages: list[Any], engine: str) -> list[Any]:
    try:
        return split_sections(pages, PART_CHARS[engine])
    except MissingDocument:
        return split_plain(name, pages, PART_CHARS[engine])


@lru_cache
def requirements(name: str, engine: str) -> list[Any]:
    return merge(read_tender(name, TimedLlm(engine, False)), Evidence(tidy_pages(list(tender_pages(name)))))


@lru_cache
def conditions(engine: str) -> list[Any]:
    """Bước chấm dùng Chương II, nơi có các điều kiện nộp hồ sơ."""
    name = TENDER_FILES[0]
    return dossier._conditions(tender_pages(name), read_tender(name, TimedLlm(engine, False)), 0)


def wanted(item: Any) -> str:
    if item.op is None or item.value is None:
        return "Có hoặc không"
    return f"{OPS[item.op]}{number_text(item.value)} {UNITS[item.unit or 'khac']}".strip()


def stream(work: Callable[[Emit], None]) -> StreamingResponse:
    """Mỗi dòng một sự kiện JSON. Lỗi cũng là một sự kiện, để trang nói được lý do."""
    events: queue.Queue[dict[str, Any] | None] = queue.Queue()

    def run() -> None:
        try:
            work(lambda kind, **data: events.put({"kind": kind, **data}))
        except (AiError, RunError, OSError, RuntimeError) as error:
            events.put({"kind": "error", "text": str(error)})
        finally:
            events.put(None)

    def lines() -> Iterator[str]:
        while (event := events.get()) is not None:
            yield json.dumps(event, ensure_ascii=False) + "\n"

    threading.Thread(target=run, daemon=True).start()
    return StreamingResponse(lines(), media_type="application/x-ndjson")


@app.get("/")
def page() -> FileResponse:
    return FileResponse(HERE / "trang.html", headers={"Cache-Control": "no-store"})


@app.get("/api/start")
def start() -> dict[str, Any]:
    folder = ROOT / "seed" / "nang_luc"
    papers = [{"name": name, "text": (folder / name).read_text(encoding="utf-8").strip()} for name in COMPANY_FILES]
    return {"tender": TENDER, "files": [{"name": name, "label": FILE_LABELS[name]} for name in TENDER_FILES],
            "papers": papers, "facts": FACTS}


@app.post("/api/read")
def read(fresh: bool = False, engine: str = "smartbot") -> StreamingResponse:
    def work(emit: Emit) -> None:
        rows: list[dict[str, Any]] = []
        for name in TENDER_FILES:
            emit("file", name=name)
            started = time.monotonic()
            pages = dossier.read_file(ROOT / "seed" / "hsmt" / name)
            emit("pages", name=name, pages=len(pages), scanned=sum(page.scanned for page in pages),
                 seconds=round(time.monotonic() - started, 1))
            replies: list[bool] = []
            found = read_tender(name, TimedLlm(engine, fresh, lambda live, seconds: replies.append(live)),
                                lambda label, items: emit("part", name=name, label=label.split("(")[-1].rstrip(")"),
                                                           found=None if items is None else len(items)))
            blocked = [{"name": item.criterion.name, "problem": item.first_problem, "fixed": item.problem is None}
                       for item in found if item.first_problem]
            merged = merge(found, Evidence(tidy_pages(list(pages))))
            rows += [{"file": name, "name": item.name, "group": item.group, "wanted": wanted(item),
                      "page": item.sources[0].page, "quote": item.sources[0].quote, "check": item.check}
                     for item in merged]
            emit("read", name=name, found=len(merged), blocked=blocked, live=any(replies))
            time.sleep(0 if any(replies) else REPLAY_PAUSE)
        emit("done", rows=rows, groups=Counter(row["group"] for row in rows))

    return stream(work)


@app.post("/api/score")
def score(body: ScoreInput) -> dict[str, Any]:
    replies: list[tuple[bool, float]] = []
    llm = TimedLlm(body.engine, body.fresh, lambda live, seconds: replies.append((live, seconds)))
    company = [FilePage(file=paper.name, page=1, text=paper.text) for paper in body.papers if paper.text.strip()]
    public = [page.text for page in tender_pages(TENDER_FILES[0])]
    try:
        result = dossier.score_files(TENDER["code"], conditions(body.engine), company, public, llm)
    except AiError as error:
        raise HTTPException(error.status, error.message) from error
    except RuntimeError as error:
        raise HTTPException(503, str(error)) from error
    quotes = {item.id: item.quote for item in conditions(body.engine)}
    rows = [{**row.model_dump(mode="json"), "quote": quotes[row.requirement_id],
             "wanted": wanted(next(item for item in conditions(body.engine) if item.id == row.requirement_id))}
            for row in result.results]
    return {"conclusion": result.conclusion, "rows": rows, "ignored": result.ignored_files,
            "live": any(live for live, _ in replies), "seconds": round(sum(seconds for _, seconds in replies), 1)}


# --- Đội agent ---
SAVER = InMemorySaver()


def team_for(report: Callable[[bool, float], None], engine: str, fresh: bool) -> sdk.Team:
    llm = TimedLlm(engine, fresh, report)
    return sdk.make_team(AGENTS, lambda level, instructions, data, output: llm.ask(instructions, data, output),
                         SAVER, check_input, check_draft)


def find_requirement(name: str, words: str, engine: str) -> Any | None:
    """Yêu cầu đã qua cổng kiểm mà câu trích có các chữ này. Mô hình có thể sót, khi đó đội agent không nhận yêu cầu ấy."""
    return next((item for item in requirements(name, engine)
                 if item.check == "ok" and re.search(words, f"{item.name}: {item.sources[0].quote}", re.IGNORECASE)), None)


def agent_input(papers: list[Paper], engine: str) -> Work:
    chosen = []
    for name, begin in AGENT_WORK:
        item = find_requirement(name, begin, engine)
        if item is None:
            continue
        source = item.sources[0]
        chosen.append({"group": item.group, "name": item.name, "condition": wanted(item), "page": source.page,
                       "quote": source.quote})
    documents = [{"kind": "DOCUMENT", "name": paper.name, "detail": "\n".join(paper.text.splitlines()[2:])}
                 for paper in papers if paper.text.strip()]
    return Work.model_validate({"tender": TENDER, "requirements": chosen, "facts": documents + FACTS})


def work_until_user(thread: str, agent: str, engine: str, fresh: bool, emit: Emit) -> None:
    """Giống sdk.run_task, nhưng báo ra từng bước mà agent vừa đi qua."""
    replies: list[tuple[bool, float]] = []
    team = team_for(lambda live, seconds: replies.append((live, seconds)), engine, fresh)
    config = sdk._config(thread)

    def begin() -> None:
        steps = team.worker.get_state(config).next
        if steps and steps[0] != "wait_user":
            emit("begin", agent=agent, step=steps[0])

    begin()
    for update in team.worker.stream(None, config, stream_mode="updates", durability="sync"):
        for step in update:
            if step in ("__interrupt__", "wait_user"):
                continue
            live, seconds = replies.pop() if replies else (False, 0.0)
            time.sleep(0 if live else REPLAY_PAUSE)
            view = sdk.read_task(team, thread)
            emit("step", agent=agent, step=step, model=step in ("write", "review"), live=live, seconds=round(seconds, 1),
                 writes=team.worker.get_state(config).values["writes"],
                 tools=update[step].get("tool_results"), view=view.model_dump(mode="json", by_alias=True))
            begin()
    emit("view", agent=agent, view=sdk.read_task(team, thread).model_dump(mode="json", by_alias=True))


@app.post("/api/agents")
def agents(body: ScoreInput) -> StreamingResponse:
    def work(emit: Emit) -> None:
        task = agent_input(body.papers, body.engine)
        team = team_for(lambda live, seconds: None, body.engine, False)
        run = uuid.uuid4().hex[:12]
        for agent in AGENTS:
            sdk.start_task(team, f"{run}-{agent.name}", agent.name, task)
        emit("run", id=run)
        with ThreadPoolExecutor(len(AGENTS)) as pool:
            for job in [pool.submit(work_until_user, f"{run}-{agent.name}", agent.name, body.engine, body.fresh, emit) for agent in AGENTS]:
                job.result()

    return stream(work)


@app.post("/api/agents/{run}/{agent}/reply")
def reply(run: str, agent: str, body: ReplyInput) -> StreamingResponse:
    def work(emit: Emit) -> None:
        team, thread = team_for(lambda live, seconds: None, body.engine, False), f"{run}-{agent}"
        sdk.reply_task(team, thread, UserReply(action=body.action, version=body.version, text=body.text,
                                               accept_problems=body.accept_problems))
        work_until_user(thread, agent, body.engine, body.fresh, emit)

    return stream(work)


# --- Họp đội: bốn agent so con số với nhau qua bảng chung, xem hop_doi.py ---
class MeetingInput(BaseModel):
    fresh: bool = False
    engine: str = "smartbot"
    choices: dict[str, int] = {}


# Chỗ lệch đang chờ người dùng chọn, theo mã lượt chạy.
MEETINGS: dict[str, list[dict[str, Any]]] = {}


def team_states(run: str, ready: bool = True) -> dict[str, TaskState]:
    """Bản nháp của cả bốn agent. Chỉ họp khi agent nào cũng đã soạn xong và chưa bản nào được duyệt."""
    team = team_for(lambda live, seconds: None, "smartbot", False)
    states = {}
    for agent in AGENTS:
        thread = f"{run}-{agent.name}"
        state = TaskState(**sdk._load(team, thread).values)
        if ready and (sdk.read_task(team, thread).status != TaskStatus.WAITING_USER or state.questions or not state.content):
            raise RuntimeError("Cả bốn agent phải soạn xong, trả lời hết câu hỏi và chưa bản nào được duyệt thì mới họp được.")
        states[agent.name] = state
    return states


def meeting_llm(body: MeetingInput, emit: Emit) -> tuple[Callable[[str], hop_doi.Ask], Emit]:
    """Hàm hỏi mô hình cho từng agent, và hàm báo sự kiện có kèm câu trả lời là mới hay phát lại."""
    replies: list[bool] = []
    llm = TimedLlm(body.engine, body.fresh, lambda live, seconds: replies.append(live))

    def report(kind: str, **data: Any) -> None:
        time.sleep(0 if any(replies) else REPLAY_PAUSE)
        emit(kind, live=any(replies), **data)

    return lambda agent: llm.ask, report


def apply_decisions(run: str, clashes: list[dict[str, Any]], body: MeetingInput, emit: Emit) -> None:
    """Agent giữ con số không được chốt tự sửa bản của mình, rồi cả đội so lại đúng một lần."""
    states = team_states(run)
    team = team_for(lambda live, seconds: None, body.engine, False)
    todo = hop_doi.changes(clashes)
    for name, items in todo.items():
        emit("changes", agent=name, items=items)
        send_decisions(team, f"{run}-{name}", states[name], items)
    with ThreadPoolExecutor(len(AGENTS)) as pool:
        for job in [pool.submit(work_until_user, f"{run}-{name}", name, body.engine, body.fresh, emit) for name in todo]:
            job.result()
    drafts = {name: state.content for name, state in team_states(run, ready=False).items()}
    ask_for, report = meeting_llm(body, emit)
    emit("again")
    left = hop_doi.compare(ask_for, drafts, report)
    emit("checked", left=[clash["name"] for clash in left])


def send_decisions(team: sdk.Team, thread: str, state: TaskState, items: list[dict[str, Any]]) -> None:
    """Trả lại bản nháp, và ghi điều đã chốt vào dữ liệu của agent để code kiểm và AI phản biện chấp nhận con số mới."""
    lines = [f"- {item['name']}: đang ghi {item['old']}, sửa thành {item['new']}." for item in items]
    note = "Cả đội đã họp và chốt. Sửa đúng các chỗ sau ở mọi nơi trong bản nháp, giữ nguyên phần còn lại:\n" + "\n".join(lines)
    answer = UserReply(action="RETURN", version=state.version, text=note)
    sdk.check_reply(team, thread, answer)
    kind = team.agents[state.agent].facts[0]
    facts = [Capability(kind=kind, name="Chốt của buổi họp đội",
                        detail=f"{item['name']}: {item['new']}. Thay cho {item['old']} trong giấy tờ cũ.") for item in items]
    answers = [Answered(questions=[f"Cả đội chốt {item['name'].lower()} thế nào?"], answer=str(item["new"])) for item in items]
    update = sdk._reply_update(state, answer) | {
        "context": state.context.model_copy(update={"capabilities": [*state.context.capabilities, *facts]}),
        "answers": [*state.answers, *answers],
        # Chỉ sửa theo điều đã chốt, không hỏi thêm người dùng ở lượt này.
        "asked": True}
    team.worker.update_state(sdk._config(thread), to_json(update), as_node="wait_user")


@app.post("/api/meeting/{run}")
def meeting(run: str, body: MeetingInput) -> StreamingResponse:
    def work(emit: Emit) -> None:
        MEETINGS.pop(run, None)
        states = team_states(run)
        ask_for, report = meeting_llm(body, emit)
        clashes = hop_doi.compare(ask_for, {name: state.content for name, state in states.items()}, report)
        hop_doi.argue(ask_for, clashes, {name: state.context.capabilities for name, state in states.items()}, report)
        if clashes and all(clash["decided"] is not None for clash in clashes):
            apply_decisions(run, clashes, body, emit)
        elif clashes:
            MEETINGS[run] = clashes
            emit("choose")
        else:
            emit("checked", left=[])

    return stream(work)


@app.post("/api/meeting/{run}/decide")
def decide(run: str, body: MeetingInput) -> StreamingResponse:
    def work(emit: Emit) -> None:
        clashes = MEETINGS.get(run)
        if clashes is None:
            raise RuntimeError("Không có buổi họp nào đang chờ bạn chọn.")
        for clash in clashes:
            if clash["decided"] is None:
                side = body.choices.get(clash["topic"], -1)
                if not 0 <= side < len(clash["sides"]):
                    raise RuntimeError(f"Bạn chưa chọn: {clash['name']}.")
        for clash in clashes:
            if clash["decided"] is None:
                hop_doi.settle(clash, clash["sides"][body.choices[clash["topic"]]]["value"])
        del MEETINGS[run]
        apply_decisions(run, clashes, body, emit)

    return stream(work)
