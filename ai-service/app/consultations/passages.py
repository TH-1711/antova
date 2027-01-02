"""Cắt tài liệu thành đoạn và chọn đoạn liên quan tới câu hỏi, bằng mã."""

import re

from app.consultations.schemas import Document, Passage
from app.core.words import fold, words

MAX_CHARS = 800
MAX_PASSAGES = 6
# Một từ trùng thì chưa đủ để coi là liên quan.
MIN_SHARED = 2
_STOP = re.compile(words("WORDS_CONSULT_STOP"))


def terms(text: str) -> set[str]:
    return {word for word in re.findall(r"\w{2,}", fold(text)) if not _STOP.fullmatch(word)}


def pick(question: str, documents: list[Document]) -> list[Passage]:
    wanted = terms(question)
    scored = [
        (len(wanted & terms(f"{document.title}\n{chunk}")), document, chunk)
        for document in documents for chunk in _chunks(document.text)
    ]
    enough = min(MIN_SHARED, len(wanted))
    best = sorted((item for item in scored if item[0] >= max(enough, 1)), key=lambda item: -item[0])
    return [
        Passage(number=number, document_id=document.id, title=document.title, text=chunk)
        for number, (_, document, chunk) in enumerate(best[:MAX_PASSAGES], start=1)
    ]


def _chunks(text: str) -> list[str]:
    """Đoạn theo dòng trống. Đoạn dài quá thì cắt theo dòng."""
    chunks: list[str] = []
    for block in re.split(r"\n\s*\n", text):
        current = ""
        for line in block.strip().splitlines():
            if current and len(current) + len(line) >= MAX_CHARS:
                chunks.append(current)
                current = ""
            current = f"{current}\n{line}" if current else line
        if current:
            chunks.append(current[:MAX_CHARS * 2])
    return chunks
