import pytest

from app.embedding.experience import asks_for_experience
from app.embedding.graph import build_graph
from app.embedding.retrieve import retrieve
from app.embedding.trace import explain, skipped_rows
from app.etl.clauses import PACK_CHARS
from app.shared import Citation, Page
from tests.tender_text import CHAPTER_I, ITEM_18, tender_pages

SMALL = 1_100
FROM_18_1 = Citation(page=17, quote="thực hiện theo quy định tại Mục 18.8 E-CDNT")
FROM_18_8 = Citation(page=20, quote="nhà thầu không phải đính kèm thư bảo lãnh mà phải cam kết trong đơn dự thầu")
FROM_DATA_ROW = Citation(page=40, quote="Giá trị bảo đảm dự thầu: [Hệ thống trích xuất từ E-TBMT]")


def found_by_one_word():
    """18.1 is found by its words, the three other clauses of the rule by the references between them."""
    return retrieve("tín dụng", build_graph(tender_pages()), SMALL)


def test_the_explanation_lists_what_was_read_and_which_clauses_the_answer_quotes() -> None:
    explanation = explain(found_by_one_word(), [FROM_18_1, FROM_18_8])

    assert [(p.id, p.number, p.pages, p.found_by, p.cited) for p in explanation.evidence] == [
        ("K1", "18.1", [17, 18], "TEXT", True),
        ("K2", "18.2", [18], "LINK", False),
        ("K3", "18.8", [20], "LINK", True),
        ("K4", "E-CDNT 18.2", [40], "LINK", False),
    ]
    assert all(passage.sent for passage in explanation.evidence)
    assert explanation.evidence[2].path == f"{CHAPTER_I} > {ITEM_18} > 18.8"


def test_each_followed_reference_is_shown_once_with_the_words_that_state_it() -> None:
    explanation = explain(found_by_one_word(), [FROM_18_8])

    assert [(s.source, s.target, s.relation, s.origin, s.page, s.quote) for s in explanation.paths] == [
        ("K1", "K3", "REFERS_TO", "CODE", 17, "Mục 18.8 E-CDNT"),
        ("K3", "K2", "REFERS_TO", "CODE", 20, "Mục 18.2 E-CDNT"),
        ("K2", "K4", "PAIRS_WITH", "CODE", 40, "E-CDNT 18.2"),
    ]


def test_the_scope_says_how_much_was_searched_even_when_nothing_is_quoted() -> None:
    explanation = explain(found_by_one_word(), [])

    assert explanation.scope.clauses_searched == 11
    assert explanation.scope.chapters == ["I", "II", "III"]
    assert explanation.scope.unresolved_links == 2
    assert [passage.cited for passage in explanation.evidence] == [False] * 4
    assert explanation.flags == []


def test_a_value_the_tender_leaves_blank_is_flagged_only_when_it_is_quoted() -> None:
    same_row = Citation(page=40, quote="E-CDNT 18.2 | Nội dung bảo đảm dự thầu")

    assert explain(found_by_one_word(), [FROM_DATA_ROW]).flags == ["VALUE_LEFT_BLANK"]
    assert explain(found_by_one_word(), [same_row]).flags == []
    assert explain(found_by_one_word(), [FROM_18_8]).flags == []


def test_an_instruction_quoted_without_its_data_sheet_row_is_flagged() -> None:
    instruction = Citation(page=18, quote="được quy định cụ thể tại E-BDL")
    found = found_by_one_word()

    assert explain(found, [instruction]).flags == ["PAIRED_ROW_NOT_CITED"]
    assert explain(found, [instruction, FROM_DATA_ROW]).flags == ["VALUE_LEFT_BLANK"]
    # The row alone carries the value of the tender, so nothing is missing.
    assert explain(found, [FROM_DATA_ROW]).flags == ["VALUE_LEFT_BLANK"]


def test_a_number_in_the_answer_that_no_quote_has_is_flagged() -> None:
    found = found_by_one_word()

    assert explain(found, [FROM_18_8], "Dưới 50 triệu đồng thì cam kết trong đơn.").flags == ["NUMBER_WITHOUT_QUOTE"]
    assert explain(found, [FROM_18_8], "Không phải đính kèm thư bảo lãnh.").flags == []
    assert explain(found, [], "Chưa tìm thấy trong 3 chương đã đọc.").flags == []


def test_a_quote_from_a_scan_or_from_a_clause_with_a_missing_reference_is_flagged() -> None:
    pages = tender_pages()
    pages[3] = Page(page=40, text=pages[3].text, scanned=True)
    found = retrieve("điều kiện xét duyệt trúng thầu", build_graph(pages), SMALL)

    flags = explain(found, [Citation(page=40, quote="Điều kiện xét duyệt trúng thầu theo Mục 40.2 E-CDNT")]).flags

    assert flags == ["FROM_SCAN", "UNRESOLVED_LINK"]


def test_a_quote_counts_only_for_the_clause_on_the_page_it_names() -> None:
    wrong_page = Citation(page=18, quote=FROM_18_8.quote)

    explanation = explain(found_by_one_word(), [wrong_page])

    assert not any(passage.cited for passage in explanation.evidence)


def test_a_tender_sent_whole_lists_only_the_quoted_clauses() -> None:
    whole = retrieve("tín dụng", build_graph(tender_pages()), max_chars=100_000)

    explanation = explain(whole, [FROM_18_8])

    assert [(p.id, p.number, p.found_by, p.cited) for p in explanation.evidence] == [("K1", "18.8", "ALL", True)]
    assert explanation.paths == []
    assert explain(whole, []).evidence == []


def test_the_explanation_is_camel_case_json_for_the_backend() -> None:
    body = explain(found_by_one_word(), [FROM_18_8]).model_dump(mode="json", by_alias=True)

    assert set(body) == {"evidence", "paths", "scope", "flags"}
    assert set(body["evidence"][0]) == {"id", "number", "path", "pages", "foundBy", "sent", "cited"}
    assert set(body["paths"][0]) == {"source", "target", "relation", "origin", "page", "quote"}
    assert set(body["scope"]) == {"clausesSearched", "chapters", "unresolvedLinks"}


def test_a_clause_the_way_went_through_is_listed_as_not_sent_and_the_way_stays_whole() -> None:
    long = "Nội dung rất dài về trình tự thực hiện. " * 40
    text = "\n".join([
        CHAPTER_I,
        "1. Phạm vi | 1.1. Phạm vi gói thầu theo Mục 2.1 E-CDNT.",
        f"2. Trình tự | 2.1. {long}Xem tiếp Mục 3.1 E-CDNT.",
        "3. Kết quả | 3.1. Kết quả được công bố trên Hệ thống.",
    ])
    found = retrieve("phạm vi", build_graph([Page(page=1, text=text)]), 400)

    explanation = explain(found, [Citation(page=1, quote="Kết quả được công bố trên Hệ thống")])

    assert [(p.id, p.number, p.sent, p.cited) for p in explanation.evidence] == [
        ("K1", "1.1", True, False), ("K2", "2.1", False, False), ("K3", "3.1", True, True),
    ]
    assert [(step.source, step.target) for step in explanation.paths] == [("K1", "K2"), ("K2", "K3")]


def test_only_the_quoted_page_of_a_clause_decides_the_scan_flag() -> None:
    pages = tender_pages()
    pages[1] = Page(page=18, text=pages[1].text, scanned=True)
    found = retrieve("tín dụng", build_graph(pages), SMALL)

    # 18.1 begins on the typed page 17 and runs on to the scanned page 18.
    assert explain(found, [FROM_18_1]).flags == []
    on_the_scan = Citation(page=18, quote="Thư bảo lãnh phải do tổ chức tín dụng trong nước phát hành")
    assert explain(found, [on_the_scan]).flags == ["FROM_SCAN"]


def test_blank_means_no_value_at_all_and_clause_names_are_not_numbers_of_the_tender() -> None:
    text = "\n".join([
        "Chương II. BẢNG DỮ LIỆU ĐẤU THẦU",
        "E-CDNT 8 | Chi phí nộp E-HSDT: [Hệ thống tự động trích xuất theo quy định hiện hành].",
        "E-CDNT 17.1 | Thời hạn hiệu lực của E-HSDT là: ≥ 60 ngày [trích xuất theo E-TBMT].",
    ])
    found = retrieve("chi phí và thời hạn hiệu lực", build_graph([Page(page=40, text=text)]), 100_000)
    fee = Citation(page=40, quote="Chi phí nộp E-HSDT: [Hệ thống tự động trích xuất theo quy định hiện hành]")
    validity = Citation(page=40, quote="Thời hạn hiệu lực của E-HSDT là: ≥ 60 ngày [trích xuất theo E-TBMT]")

    def flags(*args) -> list[str]:
        # Chương I is not loaded here, so every row also has a reference without a target.
        return [flag for flag in explain(found, *args).flags if flag != "UNRESOLVED_LINK"]

    assert flags([fee]) == ["VALUE_LEFT_BLANK"]
    assert flags([validity], "Theo E-CDNT 17.1 và Mục 17.1 Chương I, hiệu lực từ 60 ngày.") == []
    assert flags([validity], "Hiệu lực từ 90 ngày.") == ["NUMBER_WITHOUT_QUOTE"]


def test_a_quote_that_needs_the_negation_before_its_clause_counts_for_that_clause() -> None:
    filler = "Quy định chung về việc nộp hồ sơ dự thầu qua mạng của nhà thầu tham dự. " * 30
    text = "\n".join([filler[: PACK_CHARS - 40].strip() + " nhà thầu không", "được nộp phương án kỹ thuật thay thế."])
    found = retrieve("phương án kỹ thuật thay thế", build_graph([Page(page=5, text=text, scanned=True)]), 100_000)

    whole = explain(found, [Citation(page=5, quote="không được nộp phương án kỹ thuật thay thế")])
    dropped = explain(found, [Citation(page=5, quote="được nộp phương án kỹ thuật thay thế")])

    assert [p.cited for p in whole.evidence] == [True] and whole.flags == ["FROM_SCAN"]
    assert dropped.evidence == []


def test_a_quote_that_fits_several_clauses_does_not_accuse_any_of_skipping_its_row() -> None:
    text = "\n".join([
        CHAPTER_I,
        "17. Hiệu lực | 17.1. Hiệu lực được quy định tại E-BDL. 17.2. Gia hạn được quy định tại E-BDL.",
    ])
    rows = "Chương II. BẢNG DỮ LIỆU ĐẤU THẦU\nE-CDNT 17.1 | Hiệu lực 60 ngày.\nE-CDNT 17.2 | Gia hạn thêm 30 ngày."
    found = retrieve("hiệu lực", build_graph([Page(page=1, text=text), Page(page=2, text=rows)]), 100_000)
    generic = Citation(page=1, quote="được quy định tại E-BDL")
    row = Citation(page=2, quote="Gia hạn thêm 30 ngày")

    alone = explain(found, [generic])
    with_row = explain(found, [generic, row])

    assert [p.number for p in alone.evidence] == ["17.1", "17.2"]
    assert skipped_rows(found, [generic]) == [] and "PAIRED_ROW_NOT_CITED" not in alone.flags
    assert [p.number for p in with_row.evidence] == ["17.2", "E-CDNT 17.2"]
    assert skipped_rows(found, [generic, row]) == [] and "PAIRED_ROW_NOT_CITED" not in with_row.flags


@pytest.mark.parametrize("blank", [
    "là [Hệ thống trích xuất từ E-TBMT]", ": [trích xuất theo E-TBMT]", ": [hệ thống tự động trích xuất]",
    "| [Hệ thống trích xuất]", ": ............",
])
def test_every_way_of_leaving_a_value_blank_is_flagged(blank: str) -> None:
    row = f"E-CDNT 8 | Chi phí nộp E-HSDT {blank}"
    text = f"Chương II. BẢNG DỮ LIỆU ĐẤU THẦU\n{row}"
    found = retrieve("chi phí", build_graph([Page(page=40, text=text)]), 100_000)

    for quote in (row, "Chi phí nộp E-HSDT"):
        assert "VALUE_LEFT_BLANK" in explain(found, [Citation(page=40, quote=quote)]).flags


@pytest.mark.parametrize(("answer", "flagged"), [
    ("Theo Mục 18.2 và 18.8 E-CDNT thì phải cam kết.", False),
    ("Theo E-CDNT 18.2, 18.8 và E-BDL 18.2 thì phải cam kết.", False),
    ("Hạng mục 2 gồm thư bảo lãnh.", False),
    ("Hạng mục 5 tỷ đồng.", True),
    ("Danh mục 7 tỷ đồng.", True),
    ("Theo Mục 18.2 và 5 tỷ đồng.", True),
])
def test_clause_names_are_not_numbers_but_amounts_are(answer: str, flagged: bool) -> None:
    flags = explain(found_by_one_word(), [FROM_18_8], answer).flags

    assert ("NUMBER_WITHOUT_QUOTE" in flags) is flagged


@pytest.mark.parametrize(("question", "about_the_past"), [
    ("Giá cả cụ thể của gói thầu là bao nhiêu?", False),
    ("gia ca cu the cua goi thau", False),
    ("Hợp đồng ký trước đây có được tính không?", False),
    ("Lần trước nộp hồ sơ lúc nào?", False),
    ("Có ca cũ nào giống không?", True),
    ("co ca cu nao giong khong", True),
    ("Trước đây công ty thua ở điểm nào?", True),
    ("Vì sao công ty bị loại lần trước?", True),
])
def test_experience_is_asked_for_only_in_words_about_a_loss(question: str, about_the_past: bool) -> None:
    assert asks_for_experience(question) is about_the_past
