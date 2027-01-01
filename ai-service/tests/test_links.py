import pytest

from app.etl.clauses import split_clauses
from app.etl.links import Link, find_links
from app.shared import Page
from tests.tender_text import CHAPTER_I, tender_pages


def links_of(pages: list[Page]) -> list[Link]:
    return find_links(split_clauses(pages))


def test_a_reference_in_words_links_to_the_clause_it_names() -> None:
    links = links_of(tender_pages())

    assert Link("I/18.1", "I/18.8", "REFERS_TO", 17, "Mục 18.8 E-CDNT") in links
    assert Link("I/18.8", "I/18.2", "REFERS_TO", 20, "Mục 18.2 E-CDNT") in links
    assert Link("I/18.3", "I/18.2", "REFERS_TO", 18, "Mục 18.2 E-CDNT") in links


def test_a_data_sheet_row_pairs_with_the_instruction_of_the_same_number_both_ways() -> None:
    links = links_of(tender_pages())

    assert Link("II/E-CDNT 18.2", "I/18.2", "PAIRS_WITH", 40, "E-CDNT 18.2") in links
    assert Link("I/18.2", "II/E-CDNT 18.2", "PAIRS_WITH", 40, "E-CDNT 18.2") in links
    assert Link("II/E-CDNT 17.1", "I/17.1", "PAIRS_WITH", 40, "E-CDNT 17.1") in links


def test_a_reference_to_a_clause_that_was_not_loaded_is_kept_without_a_target() -> None:
    unresolved = [link for link in links_of(tender_pages()) if link.target is None]

    assert unresolved == [
        Link("II/E-CDNT 31.1", None, "PAIRS_WITH", 40, "E-CDNT 31.1"),
        Link("II/E-CDNT 31.1", None, "REFERS_TO", 40, "Mục 40.2 E-CDNT"),
    ]


def test_the_same_reference_made_twice_is_one_link_and_a_clause_never_links_to_itself() -> None:
    text = "\n".join([
        CHAPTER_I,
        "5. Tư cách hợp lệ | 5.1. Nhà thầu đáp ứng Mục 5.2 E-CDNT. Xem thêm Mục 5.2 E-CDNT và Mục 5.1 E-CDNT. "
        "5.2. Nhà thầu không đang bị cấm tham dự thầu.",
    ])

    assert links_of([Page(page=8, text=text)]) == [Link("I/5.1", "I/5.2", "REFERS_TO", 8, "Mục 5.2 E-CDNT")]


def test_a_reference_to_a_whole_item_or_to_a_heading_of_another_chapter_is_resolved() -> None:
    pages = tender_pages()
    text = "Đánh giá theo Mục 2 Chương III và Mục 17 E-CDNT, giá trị tại Mục 18.2 E-BDL."
    pages.append(Page(page=66, text=f"Chương V. YÊU CẦU VỀ KỸ THUẬT\n{text}"))

    links = [link for link in links_of(pages) if link.page == 66]

    assert [(link.target, link.quote) for link in links] == [
        ("I/17.1", "Mục 17 E-CDNT"),
        ("II/E-CDNT 18.2", "Mục 18.2 E-BDL"),
        ("III/p50#1", "Mục 2 Chương III"),
    ]


def test_every_reference_quotes_words_that_are_on_its_page() -> None:
    clauses = {clause.id: clause for clause in split_clauses(tender_pages())}

    for link in find_links(list(clauses.values())):
        texts = [part.text for part in clauses[link.source].parts if part.page == link.page]
        if link.kind == "REFERS_TO":
            assert any(link.quote in text for text in texts)


def test_a_tender_without_references_has_no_links() -> None:
    assert links_of([Page(page=1, text="Nhà thầu nộp hồ sơ trước thời điểm đóng thầu.")]) == []


def test_a_chapter_of_a_law_is_not_taken_for_a_chapter_of_the_tender() -> None:
    pages = tender_pages()
    pages[0] = Page(page=17, text=pages[0].text + " Xem Mục 1 Chương III Nghị định số 214/2025/NĐ-CP.")

    assert not [link for link in links_of(pages) if "Chương III" in link.quote]


def test_a_number_with_the_chapter_of_the_instructions_or_the_data_sheet_finds_its_clause() -> None:
    pages = tender_pages()
    pages[4] = Page(page=50, text=pages[4].text + "\nXem Mục 18.2 Chương I và Mục 18.2 Chương II.")

    targets = {link.quote: link.target for link in links_of(pages) if "Chương" in link.quote}

    assert targets == {"Mục 18.2 Chương I": "I/18.2", "Mục 18.2 Chương II": "II/E-CDNT 18.2"}


def refers(sentence: str) -> list[tuple[str | None, str]]:
    """Targets and quotes of the references one sentence of Chương V makes, over the sample tender."""
    pages = [*tender_pages(), Page(page=66, text=f"Chương V. YÊU CẦU VỀ KỸ THUẬT\n{sentence}")]
    return [(link.target, link.quote) for link in links_of(pages) if link.page == 66]


@pytest.mark.parametrize(("sentence", "targets"), [
    ("Xem Mục 18.2 và 18.8 E-CDNT.", ["I/18.2", "I/18.8"]),
    ("Xem Mục 18.2, 18.8 E-CDNT.", ["I/18.2", "I/18.8"]),
    ("Xem Mục 18.2 của E-CDNT.", ["I/18.2"]),
    ("Xem Mục 18.2, E-CDNT.", ["I/18.2"]),
    ("Xem mục 18.2 E-CDNT.", ["I/18.2"]),
    ("Thực hiện theo E-CDNT 18.2 nêu trên.", ["I/18.2"]),
    ("Xem Mục 2, Chương III.", ["III/p50#1"]),
    ("Xem Mục 2 của Chương III.", ["III/p50#1"]),
])
def test_common_ways_of_writing_a_reference_are_links(sentence: str, targets: list[str]) -> None:
    assert [target for target, _ in refers(sentence)] == targets


@pytest.mark.parametrize("sentence", [
    "Xem Mục 40.2 và 40.3 E-CDNT.", "Theo E-CDNT 40.2 và 40.3.",
])
def test_each_missing_number_of_a_list_is_an_open_link(sentence: str) -> None:
    assert [target for target, _ in refers(sentence)] == [None, None]


@pytest.mark.parametrize("sentence", [
    "Hạng mục 2, Chương III gồm máy tính.", "Xem danh mục 18 E-CDNT.", "Cột hai | E-CDNT 18.2 | Nội dung khác.",
    "Theo quy định tại mục E-CDNT 18.2 Chương này.", "Xem Mục 1, Chương III, Nghị định số 24/2099/NĐ-CP.",
])
def test_words_that_are_not_a_reference_make_no_link(sentence: str) -> None:
    assert [quote for _, quote in refers(sentence) if "18.2" in quote or "Chương III" in quote] == []


def test_the_label_of_a_data_row_is_not_a_reference_to_its_instruction() -> None:
    links = links_of(tender_pages())

    assert [link for link in links if link.kind == "REFERS_TO" and link.source == "II/E-CDNT 18.2"] == []


def test_a_numbered_part_of_a_heading_links_to_the_piece_that_holds_it() -> None:
    filler = "Nội dung đánh giá chung của hồ sơ dự thầu. " * 30
    heading = "Chương III. TIÊU CHUẨN ĐÁNH GIÁ\nMục 2. Tiêu chuẩn năng lực"
    pages = [
        Page(page=1, text=f"{heading}\n2.1. {filler}\n2.2. Nhân sự chủ chốt. {filler}"),
        Page(page=2, text="Chương V. YÊU CẦU\nXem Mục 2.2 Chương III và Mục 2.9 Chương III."),
    ]
    clauses = split_clauses(pages)
    holder = next(c.id for c in clauses if c.text.startswith("2.2."))

    targets = [link.target for link in find_links(clauses) if link.page == 2]

    assert holder != clauses[0].id
    assert targets == [holder, None]


@pytest.mark.parametrize("leader", [" ", " ........ ", " … "])
def test_a_line_of_the_contents_is_not_taken_for_the_heading(leader: str) -> None:
    pages = [
        Page(page=2, text=f"Chương III. TIÊU CHUẨN ĐÁNH GIÁ{leader}45\nMục 2. Tiêu chuẩn năng lực{leader}46"),
        Page(page=3, text=f"Chương IV. BIỂU MẪU{leader}60"),
        Page(page=45, text="Chương III. TIÊU CHUẨN ĐÁNH GIÁ\nMục 2. Tiêu chuẩn năng lực\nDoanh thu tối thiểu."),
        Page(page=60, text="Chương V. YÊU CẦU\nXem Mục 2 Chương III."),
    ]
    clauses = {clause.id: clause for clause in split_clauses(pages)}

    link, = [link for link in find_links(list(clauses.values())) if link.page == 60]

    assert clauses[link.target].page == 45
