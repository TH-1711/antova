from app.embedding.graph import build_graph
from app.embedding.retrieve import retrieve
from app.embedding.trace import explain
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
