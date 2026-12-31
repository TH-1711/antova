"""Finds, in the company files, what answers each requirement. The model reads, this code checks every quote.

The model is asked by requirement id, so no shared vocabulary of metrics is needed between tender and company files.
It is not told the threshold: a reader that knows the wanted number tends to find it.
"""

import re
import unicodedata
from collections import defaultdict
from collections.abc import Callable, Sequence
from decimal import Decimal
from itertools import batched

from app.core.text import text
from app.core.words import words
from app.etl.evidence import Evidence, normalize
from app.llm.client import Llm
from app.llm.masking import MASK, find_quote
from app.model.score import CheckedReading, Condition, FilePage, Finding, Reading
from app.requirements.criteria import Unit
from app.service.bid_price import find_bid_prices
from app.service.numbers import Number, find_numbers, plain
from app.shared import ApiModel

CONDITIONS_PER_CALL = 20
CHARS_PER_CALL = 20_000
# Not \b: file names put the code after an underscore, which counts as a letter.
_TENDER_CODE = re.compile(rf"(?<![^\W_]){words('WORDS_TENDER_CODE')}(?!\d)", re.IGNORECASE)
# "một trăm hai mươi (120) ngày": the brackets would separate the number from its unit.
_BRACKETS = re.compile(r"\((\d[\d.,]*)\)")
_START = re.compile(rf"{words('WORDS_COUNTED_FROM')}\s+([^.,;)\n]+)")
START_WITHIN = 80

INSTRUCTIONS = """
Đọc giấy tờ của nhà thầu (pages) và tìm chỗ trả lời từng câu hỏi (questions).

- Mỗi chỗ tìm thấy là một dòng trong readings, ghi conditionId của câu hỏi, file, page và quote.
- Nhiều giấy tờ cùng trả lời một câu hỏi thì ghi đủ từng dòng, kể cả khi chúng mâu thuẫn nhau.
- Không thấy chỗ nào trả lời thì bỏ qua câu hỏi đó. Thiếu thông tin không phải là không đáp ứng.
- Câu hỏi có unit: finding là VALUE, value là con số trong giấy tờ, chép đúng số và đơn vị giấy tờ dùng, không đổi đơn vị.
  Chỉ lấy con số nói về đúng thứ được hỏi. Ví dụ số ngày hiệu lực của hồ sơ dự thầu khác số ngày của bảo lãnh.
- Câu hỏi không có unit: value là null. finding là MEETS khi giấy tờ cho thấy đã đáp ứng yêu cầu ở requirement,
  là FAILS khi giấy tờ tự ghi rõ là chưa có hoặc làm trái yêu cầu đó.
  Giấy tờ chỉ nhắc tới, hoặc tự nói là chưa đối chiếu được, thì bỏ qua.
- quote: chép liền mạch từng ký tự từ đúng một trang, dưới 300 ký tự, đủ thấy nội dung và con số,
  không bỏ chữ phủ định đứng trước.
""".strip()


class Question(ApiModel):
    condition_id: str
    name: str
    unit: Unit | None
    requirement: str | None
    documents: list[str]


class ReadingInput(ApiModel):
    questions: list[Question]
    pages: list[FilePage]


class ReadingOutput(ApiModel):
    readings: list[Reading]


def other_tender_files(pages: Sequence[FilePage], tender_code: str) -> list[str]:
    """Files whose name or text gives another tender, not this one. Such a guarantee proves nothing here."""
    codes: dict[str, set[str]] = defaultdict(set)
    for page in pages:
        codes[page.file] |= {code.upper() for code in _TENDER_CODE.findall(f"{page.file}\n{page.text}")}
    return sorted(file for file, found in codes.items() if found and tender_code.upper() not in found)


def hide_bid_prices(pages: Sequence[FilePage], public: Sequence[str]) -> list[FilePage]:
    hidden = []
    for page in pages:
        content = unicodedata.normalize("NFC", page.text)
        for price in reversed(find_bid_prices(content, public)):
            content = content[:price.start] + MASK + content[price.end:]
        hidden.append(page.model_copy(update={"text": content}))
    return hidden


def read_company(conditions: Sequence[Condition], pages: Sequence[FilePage], llm: Llm) -> dict[str, list[CheckedReading]]:
    """pages must already be free of bid prices. Conditions without any reading are absent from the result."""
    by_id = {condition.id: condition for condition in conditions if condition.problem is None}
    found: dict[str, list[CheckedReading]] = defaultdict(list)
    check = _checker(by_id, pages)
    for asked in batched(by_id.values(), CONDITIONS_PER_CALL):
        questions = [_question(condition) for condition in asked]
        for part in _parts(pages):
            for reading in llm.ask(INSTRUCTIONS, ReadingInput(questions=questions, pages=part), ReadingOutput).readings:
                if reading.condition_id in by_id:
                    found[reading.condition_id].append(check(reading))
    return dict(found)


def _checker(by_id: dict[str, Condition], pages: Sequence[FilePage]) -> Callable[[Reading], CheckedReading]:
    files: dict[str, list[FilePage]] = defaultdict(list)
    for page in pages:
        files[page.file].append(page)
    sources = {file: Evidence(list(own)) for file, own in files.items()}
    scans = {(page.file, page.page) for page in pages if page.scanned}

    def check(reading: Reading) -> CheckedReading:
        return CheckedReading(
            reading=reading, scanned=(reading.file, reading.page) in scans,
            problem=_problem(reading, by_id[reading.condition_id], sources), counted_from=_counted_from(reading, pages),
        )

    return check


def number_in_quote(reading: Reading) -> Number | None:
    """The number as written in the quote. Its unit and scale come from the quote, never from the model."""
    if reading.value is None:
        return None
    wanted = plain(Decimal(str(reading.value)))
    numbers = find_numbers(_BRACKETS.sub(r"\1", reading.quote))
    matches = [number for number in numbers if wanted in _ways_to_say(number)]
    # "100 days" beats a lone 100 elsewhere in the same quote.
    return max(matches, key=lambda number: number.bare is not None, default=None)


def _ways_to_say(number: Number) -> set[str]:
    """A model reading "115 triệu" may answer 115.000.000 or 115."""
    first = find_numbers(number.text.split()[0])
    return {number.key[1], *([number.bare[1]] if number.bare else []), *(part.key[1] for part in first)}


def _counted_from(reading: Reading, pages: Sequence[FilePage]) -> str | None:
    """The day a duration starts, such as "ngày đóng thầu". Read from the page, as the quote may stop before it."""
    page = next((p for p in pages if (p.file, p.page) == (reading.file, reading.page)), None)
    content, quote = normalize(page.text if page else ""), normalize(reading.quote)
    for start, end in find_quote(content, quote):
        # The number may be anywhere in the quote, and the start day right after it.
        found = _START.search(content[start:end + START_WITHIN])
        if found and not re.search(r"[.;]\s", content[end:start + found.start()]):
            return found[1].strip()
    return None


def _question(condition: Condition) -> Question:
    measured = condition.measured
    return Question(condition_id=condition.id, name=condition.name, unit=condition.unit if measured else None,
                    requirement=None if measured else condition.quote, documents=condition.documents)


def _problem(reading: Reading, condition: Condition, sources: dict[str, Evidence]) -> str | None:
    if reading.file not in sources:
        return text("reading.UNKNOWN_FILE", file=reading.file)
    problem = sources[reading.file].problem(reading.page, reading.quote)
    if problem:
        return problem
    if not condition.measured:
        # A number answers nothing here. Counted as an answer, it would look like two files that disagree.
        return text("reading.VERDICT_MISSING") if reading.finding == Finding.VALUE else None
    if reading.finding != Finding.VALUE or reading.value is None:
        return text("reading.VALUE_MISSING")
    return None if number_in_quote(reading) else text("reading.VALUE_NOT_IN_QUOTE", value=f"{reading.value:g}")


def _parts(pages: Sequence[FilePage]) -> list[list[FilePage]]:
    parts: list[list[FilePage]] = [[]]
    for page in pages:
        if not page.text.strip():
            continue
        if parts[-1] and sum(len(p.text) for p in parts[-1]) + len(page.text) > CHARS_PER_CALL:
            parts.append([])
        parts[-1].append(page)
    return [part for part in parts if part]
