"""Cắt HSMT theo Chương và Mục, chỉ giữ phần chứa yêu cầu đối với nhà thầu."""

import re
from dataclasses import dataclass, field

from app.errors import MissingDocument
from app.shared import Page

# Bảng dữ liệu đấu thầu, tiêu chuẩn đánh giá, yêu cầu về kỹ thuật.
CHAPTERS = ("II", "III", "V")
# Mục này chỉ nói cách bên mời thầu so giá, không đặt điều kiện cho nhà thầu.
SKIPPED = re.compile(r"^Mục \d+\. .*đánh giá về (tài chính|giá)", re.IGNORECASE)
MAX_CHARS = 12_000
# Mục ngắn hơn mức này thì gộp vào mục đứng trước, khỏi tốn một lượt gọi.
MIN_CHARS = 1_000

# Docling dồn tên Phần và tên Chương vào một dòng khi hai tiêu đề đứng liền nhau.
_CHAPTER = re.compile(r"^(?:Phần \d+\w?\. .+ )?Chương ([IVX]+)\. (.+)$")
_PART = re.compile(r"^Phần \d+\w?\. (.+)$")
_ITEM = re.compile(r"^Mục \d+\. .+")


@dataclass(frozen=True)
class Section:
    """Một phần đủ ngắn cho một lượt gọi. Trang nằm ở hai phần thì mỗi phần giữ đúng đoạn của mình."""

    chapter: str
    title: str
    pages: tuple[Page, ...]

    @property
    def label(self) -> str:
        first, last = self.pages[0].page, self.pages[-1].page
        return f"Chương {self.chapter}. {self.title} (tr. {first}-{last})"


@dataclass
class _Block:
    chapter: str
    title: str
    lines: list[tuple[int, str]] = field(default_factory=list)

    @property
    def size(self) -> int:
        return sum(len(text) + 1 for _, text in self.lines)


def split_sections(pages: list[Page], max_chars: int = MAX_CHARS) -> list[Section]:
    blocks = _merge_short(_blocks(pages))
    missing = [name for name in CHAPTERS if name not in {block.chapter for block in blocks}]
    if missing:
        raise MissingDocument(f"Không tìm thấy Chương {', '.join(missing)} trong HSMT.")
    return [Section(b.chapter, b.title, part) for b in blocks for part in _parts(b.lines, max_chars)]


def split_plain(title: str, pages: list[Page], max_chars: int = MAX_CHARS) -> list[Section]:
    """For a file that is only one part of the tender documents, so it does not have the three chapters."""
    lines = [(page.page, line) for page in pages for line in page.text.split("\n") if line.strip()]
    return [Section("", title, part) for part in _parts(lines, max_chars) if part]


def _blocks(pages: list[Page]) -> list[_Block]:
    blocks = [_Block("", "")]
    for page in pages:
        for line in page.text.split("\n"):
            chapter, part = _CHAPTER.match(line), _PART.match(line)
            # Tiêu đề thật viết hoa toàn bộ. Dòng trong mục lục và dòng dẫn chiếu thì không.
            if chapter and chapter[2].isupper():
                blocks.append(_Block(chapter[1], chapter[2]))
            elif part and part[1].isupper():
                blocks.append(_Block("", line))
            elif _ITEM.match(line):
                blocks.append(_Block(blocks[-1].chapter, line))
            blocks[-1].lines.append((page.page, line))
    return [block for block in blocks if block.chapter in CHAPTERS and not SKIPPED.match(block.title)]


def _merge_short(blocks: list[_Block]) -> list[_Block]:
    merged: list[_Block] = []
    for block in blocks:
        previous = merged[-1] if merged else None
        if previous and previous.chapter == block.chapter and min(previous.size, block.size) < MIN_CHARS:
            title = previous.title if previous.size >= block.size else block.title
            merged[-1] = _Block(block.chapter, title, previous.lines + block.lines)
        else:
            merged.append(block)
    return merged


def _parts(lines: list[tuple[int, str]], max_chars: int) -> list[tuple[Page, ...]]:
    """Cắt ở ranh giới dòng, tức là ranh giới đoạn hoặc hàng của bảng."""
    parts: list[dict[int, list[str]]] = [{}]
    size = 0
    for number, line in lines:
        if size and size + len(line) > max_chars:
            parts.append({})
            size = 0
        parts[-1].setdefault(number, []).append(line)
        size += len(line) + 1
    return [tuple(Page(page=n, text="\n".join(texts)) for n, texts in part.items()) for part in parts]
