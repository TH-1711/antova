from app.etl.clauses import MAX_CLAUSE_CHARS, PACK_CHARS, Clause, split_clauses
from app.shared import Page
from tests.tender_text import CHAPTER_I, ITEM_18, tender_pages


def by_number(clauses: list[Clause]) -> dict[str, Clause]:
    return {clause.number: clause for clause in clauses if clause.number}


def test_numbered_items_and_data_rows_become_clauses() -> None:
    clauses = by_number(split_clauses(tender_pages()))

    assert list(clauses) == [
        "17.1", "17.2", "18.1", "18.2", "18.3", "18.8", "19.1", "E-CDNT 17.1", "E-CDNT 18.2", "E-CDNT 31.1",
    ]
    assert clauses["18.8"].id == "I/18.8"
    assert clauses["18.8"].path == f"{CHAPTER_I} > {ITEM_18} > 18.8"
    assert clauses["E-CDNT 18.2"].id == "II/E-CDNT 18.2"
    assert clauses["E-CDNT 18.2"].path == "Chương II. BẢNG DỮ LIỆU ĐẤU THẦU > E-CDNT 18.2"


def test_a_clause_that_runs_over_a_page_break_keeps_each_page_apart() -> None:
    clause = by_number(split_clauses(tender_pages()))["18.1"]

    assert [part.page for part in clause.parts] == [17, 18]
    assert clause.parts[1].text == "Thư bảo lãnh phải do tổ chức tín dụng trong nước phát hành."
    assert clause.page == 17


def test_a_number_mentioned_inside_a_sentence_does_not_start_a_clause() -> None:
    clauses = split_clauses(tender_pages())

    # "Mục 18.2 E-CDNT" appears in 18.3 and 18.8, after the real 18.2.
    assert [clause.number for clause in clauses].count("18.2") == 1
    assert "theo quy định tại Mục 18.2 E-CDNT nhỏ hơn 50 triệu đồng" in by_number(clauses)["18.8"].text


def test_every_part_is_a_quote_from_its_own_page() -> None:
    pages = {page.page: page.text for page in tender_pages()}

    for clause in split_clauses(tender_pages()):
        for part in clause.parts:
            for line in part.text.split("\n"):
                assert line in pages[part.page]


def test_no_sentence_is_lost_and_ids_are_unique() -> None:
    clauses = split_clauses(tender_pages())
    text = "\n".join(clause.text for clause in clauses)

    assert "Doanh thu bình quân hằng năm" in text
    assert "19.1. Thời điểm đóng thầu là thời điểm quy định tại E-TBMT." in text
    assert len({clause.id for clause in clauses}) == len(clauses)
    # A chapter heading lives in the paths, not in a clause of its own.
    assert CHAPTER_I not in text


def test_paragraphs_without_numbers_are_packed_under_their_heading() -> None:
    clauses = [clause for clause in split_clauses(tender_pages()) if clause.chapter == "III"]

    assert [clause.number for clause in clauses] == [""]
    assert clauses[0].path == (
        "Chương III. TIÊU CHUẨN ĐÁNH GIÁ E-HSDT > Mục 2. Tiêu chuẩn đánh giá về năng lực và kinh nghiệm"
    )
    assert clauses[0].id == "III/p50#1"
    assert clauses[0].text.startswith("Mục 2. Tiêu chuẩn đánh giá")


def test_a_tender_without_any_numbering_is_still_split_into_small_clauses() -> None:
    paragraph = "Nhà thầu phải nộp đủ tài liệu theo yêu cầu của hồ sơ mời thầu. " * 8
    pages = [Page(page=1, text="\n".join([paragraph.strip()] * 10))]

    clauses = split_clauses(pages)

    assert len(clauses) > 1
    assert all(len(clause.text) <= PACK_CHARS for clause in clauses)
    assert all(clause.number == "" and clause.chapter == "" for clause in clauses)


def test_an_item_in_plain_text_is_split_at_its_first_sub_clause() -> None:
    text = "\n".join([
        CHAPTER_I,
        "1. Phạm vi gói thầu 1.1. Chủ đầu tư mời nhà thầu nộp E-HSDT. 1.2. Tên gói thầu ghi tại E-BDL.",
        "2. Nguồn vốn Nguồn vốn để sử dụng cho gói thầu được quy định tại E-BDL.",
    ])

    clauses = by_number(split_clauses([Page(page=6, text=text)]))

    assert list(clauses) == ["1.1", "1.2", "2"]
    assert clauses["1.2"].path == f"{CHAPTER_I} > 1. Phạm vi gói thầu > 1.2"


def test_a_numbered_clause_that_never_ends_is_cut_off() -> None:
    line = "Nội dung tiếp theo của hồ sơ mời thầu không có tiêu đề chương. " * 20
    pages = [Page(page=1, text="\n".join(["E-CDNT 31.1 | Điều kiện xét duyệt trúng thầu.", *[line.strip()] * 12]))]

    clauses = split_clauses(pages)

    assert clauses[0].number == "E-CDNT 31.1"
    assert len(clauses[0].text) <= MAX_CLAUSE_CHARS
    assert len(clauses) > 1


def test_a_scanned_page_marks_its_clauses_and_empty_pages_give_none() -> None:
    scan = Page(page=3, text="E-CDNT 17.1 | Thời hạn hiệu lực của E-HSDT là 60 ngày.", scanned=True)

    assert split_clauses([scan])[0].scanned is True
    assert split_clauses([Page(page=1, text=" \n| ")]) == []


def test_a_numbered_list_inside_an_item_is_not_taken_for_the_next_items() -> None:
    plain = "\n".join([
        CHAPTER_I,
        "1. Thành phần E-HSDT 1.1. E-HSDT gồm các tài liệu sau:",
        "1. Đơn dự thầu.", "2. Bảo lãnh dự thầu.", "3. Hợp đồng tương tự.",
        "2. Nguồn vốn 2.1. Nguồn vốn được quy định tại E-BDL.",
    ])
    rows = "\n".join([
        CHAPTER_I,
        "1. Thành phần E-HSDT | 1.1. E-HSDT gồm các tài liệu sau:",
        "1. Đơn dự thầu.", "2. Bảo lãnh dự thầu.", "3. Hợp đồng tương tự.",
        "2. Nguồn vốn | 2.1. Nguồn vốn được quy định tại E-BDL.",
    ])

    for text in (plain, rows):
        clauses = by_number(split_clauses([Page(page=6, text=text)]))
        assert list(clauses) == ["1.1", "2.1"]
        assert clauses["1.1"].text.endswith("3. Hợp đồng tương tự.")


def test_a_chapter_heading_repeated_at_the_top_of_a_page_does_not_end_the_item() -> None:
    pages = [
        Page(page=1, text=f"{CHAPTER_I}\n{ITEM_18} | 18.1. Nhà thầu phải thực hiện biện pháp bảo đảm dự thầu."),
        Page(page=2, text=f"{CHAPTER_I}\n| 18.2. Giá trị được quy định tại E-BDL. 18.3. Bảo đảm không hợp lệ."),
    ]

    clauses = by_number(split_clauses(pages))

    assert list(clauses) == ["18.1", "18.2", "18.3"]
    assert clauses["18.2"].path == f"{CHAPTER_I} > {ITEM_18} > 18.2"


def test_a_data_row_whose_label_the_reader_broke_is_still_a_row() -> None:
    text = "\n".join([
        "Chương II. BẢNG DỮ LIỆU ĐẤU THẦU",
        "E-CDNT 17.1 | Thời hạn hiệu lực của E-HSDT là: ≥ 60 ngày.",
        "E- CDNT 18.2 | Nội dung bảo đảm dự thầu: 30.000.000 VND.",
    ])

    clauses = by_number(split_clauses([Page(page=40, text=text)]))

    assert list(clauses) == ["E-CDNT 17.1", "E-CDNT 18.2"]
    assert clauses["E-CDNT 17.1"].text == "E-CDNT 17.1 | Thời hạn hiệu lực của E-HSDT là: ≥ 60 ngày."


def test_an_item_in_plain_lines_after_an_item_in_a_table_row_is_still_an_item() -> None:
    pages = [Page(page=1, text="\n".join([
        CHAPTER_I,
        "17. Hiệu lực | 17.1. Hiệu lực theo E-BDL.",
        ITEM_18,
        "18.1. Nhà thầu phải bảo đảm dự thầu.",
    ]))]

    clauses = by_number(split_clauses(pages))

    assert list(clauses) == ["17.1", "18.1"]
    assert clauses["17.1"].text == "17.1. Hiệu lực theo E-BDL."
    assert clauses["18.1"].path == f"{CHAPTER_I} > {ITEM_18} > 18.1"


def test_a_sub_clause_typed_without_the_last_dot_is_split_only_where_the_count_goes_on() -> None:
    pages = [Page(page=1, text="\n".join([
        CHAPTER_I,
        f"{ITEM_18} | 18.1 Nhà thầu phải bảo đảm dự thầu.",
        "18.2 Giá trị được quy định tại E-BDL, tối đa",
        "18.5 Tỷ đồng theo giá gói thầu, hoặc",
        "18.3 tỷ đồng đối với phần còn lại. Xem thêm 18.3 Bảo đảm.",
        "18.3 VND là đơn vị tính.",
        "18.3 Bảo đảm không hợp lệ.",
    ]))]

    clauses = by_number(split_clauses(pages))

    assert list(clauses) == ["18.1", "18.2", "18.3"]
    assert clauses["18.2"].text.endswith("18.3 VND là đơn vị tính.")
