import re

from app.core.words import fold
from app.reasons.schemas import ReasonRequest, ReasonResult, ReasonSignal, Topic

# "Không ngại xa", "không phải vì giá" are not complaints.
_NOT_A_COMPLAINT = r"khong (?:ngai|phai|che|sao)"
# Words without accents, except "xa", which would also match "xã". TEMPORARY comes first, because "tháng này kín việc" must not count as a dislike.
_WORDS: tuple[tuple[Topic, str], ...] = (
    ("TEMPORARY", r"ban viec|dang ban|kin viec|thang nay|quy nay|het nguoi"),
    ("INVESTOR", r"chu dau tu|thanh toan|ben nay|ben moi thau"),
    ("CAPABILITY", r"chung chi|nang luc|kinh nghiem|nhan su|chua du|thieu"),
    ("PROVINCE", r"dia ban|di lai"),
    ("PRICE_LOW", r"gia thap|re qua|goi nho|nho qua|it tien"),
    ("PRICE_HIGH", r"gia cao|goi lon|lon qua|qua suc"),
    ("CATEGORY", r"linh vuc|khong phai nghe|trai nganh|chuyen mon"),
)


def read(request: ReasonRequest) -> ReasonResult:
    """GIẢ LẬP: dò từ khóa trong từng vế câu, không hiểu nghĩa."""
    found: dict[Topic, str] = {}
    for part in re.split(r"[.,;\n]+", request.reason):
        topic = _topic_of(part)
        if topic:
            found.setdefault(topic, part.strip())
    signals = [ReasonSignal(topic=topic, quote=quote) for topic, quote in found.items()]
    return ReasonResult(mode="MOCK", signals=signals or [ReasonSignal(topic="OTHER", quote=request.reason.strip())])


def _topic_of(part: str) -> Topic | None:
    plain = fold(part)
    if re.search(_NOT_A_COMPLAINT, plain):
        return None
    for topic, words in _WORDS:
        if re.search(words, plain):
            return topic
    return "PROVINCE" if re.search(r"\bxa\b", part.lower()) else None
