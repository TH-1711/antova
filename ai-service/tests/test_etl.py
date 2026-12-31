"""Đọc PDF, cắt mục và đối chiếu câu trích."""

from pathlib import Path

import pytest

from app.errors import MissingDocument
from app.etl.evidence import Evidence
from app.etl.reader import read_pages
from app.etl.sections import split_sections
from app.shared import Page
from tests.pdf import line, text, write_pdf

REAL = Path(__file__).parents[2] / "samples/hsmt-ban-quyen-pm/e-hsmt-ban-quyen-pm.pdf"


def table(top: int, bottom: int, *, closed_top: bool = True) -> list[str]:
    borders = [line(x, top, x, bottom) for x in (50, 300, 500)] + [line(50, bottom, 500, bottom)]
    return borders + ([line(50, top, 500, top)] if closed_top else [])


def test_wrapped_cells_are_not_interleaved(tmp_path: Path) -> None:
    page = table(100, 150) + [
        text(55, 115, "co gia tri toi"), text(305, 115, "Phai thoa man"),
        text(55, 135, "thieu la 1.900.000.000"), text(305, 135, "yeu cau nay"),
    ]
    pages = read_pages(write_pdf(tmp_path / "a.pdf", [page]))
    assert pages[0].text == "co gia tri toi thieu la 1.900.000.000 | Phai thoa man yeu cau nay"


def test_row_continued_from_previous_page_is_kept(tmp_path: Path) -> None:
    page = [*table(60, 100, closed_top=False), text(55, 80, "Gia han ban quyen"), text(305, 80, "Khong co cam ket"),
            line(50, 100, 500, 100), *table(100, 130), text(55, 120, "Thoi gian"), text(305, 120, "01 nam")]
    pages = read_pages(write_pdf(tmp_path / "a.pdf", [page]))
    assert pages[0].text.split("\n") == ["Gia han ban quyen | Khong co cam ket", "Thoi gian | 01 nam"]


def test_scanned_pdf_is_reported(tmp_path: Path) -> None:
    with pytest.raises(MissingDocument, match="scan"):
        read_pages(write_pdf(tmp_path / "a.pdf", [[]]))


def test_sections_skip_contents_page_and_unneeded_chapters() -> None:
    pages = [
        Page(page=1, text="Chương II. Bảng dữ liệu đấu thầu\nChương III. Tiêu chuẩn đánh giá"),
        Page(page=2, text="Chương II. BẢNG DỮ LIỆU\nE-CDNT 1.1"),
        Page(page=3, text="Chương III. TIÊU CHUẨN\nMục 1. Hợp lệ\n" + "a" * 1200),
        Page(page=4, text="cuối mục 1\nMục 4. Tiêu chuẩn đánh giá về tài chính\nso giá"),
        Page(page=5, text="Chương IV. BIỂU MẪU\nmẫu"),
        Page(page=6, text="Chương V. KỸ THUẬT\nMục 1. Yêu cầu\nbảo hành"),
    ]
    sections = split_sections(pages)
    assert [section.chapter for section in sections] == ["II", "III", "V"]
    assert [page.page for page in sections[1].pages] == [3, 4]
    assert "so giá" not in sections[1].pages[-1].text
    with pytest.raises(MissingDocument, match="Chương V"):
        split_sections(pages[:5])


def test_chapter_sharing_a_line_with_its_part_is_found() -> None:
    lines = ["Chương II. BẢNG DỮ LIỆU", "Chương III. TIÊU CHUẨN", "Phần 2. YÊU CẦU Chương V. KỸ THUẬT"]
    sections = split_sections([Page(page=n, text=line) for n, line in enumerate(lines, 1)])
    assert [section.chapter for section in sections] == ["II", "III", "V"]


def test_long_section_is_split_between_lines() -> None:
    pages = [Page(page=n, text=f"Chương {name}. TIÊU ĐỀ\n" + "\n".join(["x" * 90] * 20))
             for n, name in enumerate(("II", "III", "V"), 1)]
    sections = split_sections(pages, max_chars=1000)
    assert len(sections) == 6
    assert all(sum(len(page.text) for page in section.pages) <= 1000 for section in sections)


SOURCE = Evidence([
    Page(page=1, text="Giá trị tối thiểu: 1.900.000.000 VND.\nThiếu giấy này không phải là lý do loại bỏ nhà thầu."),
    Page(page=2, text="- Ví dụ 1: Gói thầu X có hợp đồng trị giá 900.000.000 đồng, trong đó"),
    Page(page=3, text="đã bàn giao 1 chiếc với giá trị 450.000.000 đồng.\n(12) Cam kết bảo hành 12 tháng."),
    Page(page=4, text="Tỷ lệ tăng tối đa là 0 [ghi tỷ lệ nhưng không vượt 10%]; Hiệu lực ≥ 60 ngày [trích xuất theo E-TBMT]"),
    Page(page=5, text="Cam kết bảo hành 12 tháng."),
])


@pytest.mark.parametrize(("page", "quote", "reason"), [
    (1, "giá trị  tối thiểu:\n1.900.000.000 VND", None),
    (3, "Cam kết bảo hành 12 tháng", None),
    (4, "Hiệu lực ≥ 60 ngày [trích xuất theo E-TBMT]", None),
    (1, "Giá trị tối thiểu: 2.900.000.000 VND", "Không thấy"),
    (2, "Cam kết bảo hành 12 tháng", "trang 3, 5"),
    (1, "900.000.000 VND", "cắt giữa"),
    (1, "phải là lý do loại bỏ nhà thầu", "bỏ mất chữ"),
    (2, "hợp đồng trị giá 900.000.000 đồng", "ví dụ minh họa"),
    (3, "với giá trị 450.000.000 đồng", "ví dụ minh họa"),
    (4, "nhưng không vượt 10%", "hướng dẫn"),
    (1, "VND", "quá ngắn"),
])
def test_quote_must_be_real_and_in_context(page: int, quote: str, reason: str | None) -> None:
    problem = SOURCE.problem(page, quote)
    assert problem is None if reason is None else reason in (problem or "")


@pytest.mark.skipif(not REAL.exists(), reason="HSMT thật không nằm trong repo")
def test_real_document_reads_cleanly() -> None:
    pages = read_pages(REAL)
    assert "có giá trị tối thiểu là 1.900.000.000" in pages[49].text
    assert "Có quy mô (giá trị) tối thiểu: 900.000.000 VND" in pages[50].text
    assert "Gia hạn bản quyền cập nhật tính năng bảo mật" in pages[64].text
    numbers = {page.page for section in split_sections(pages) for page in section.pages}
    assert numbers == {*range(36, 67), *range(130, 134)}
