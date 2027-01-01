import unicodedata

from app.embedding.graph import Graph, build_graph
from app.embedding import retrieve as retrieval
from app.embedding.retrieve import LABEL, labelled_pages, quotable_parts, retrieve, sends_whole
from app.etl.clauses import PACK_CHARS, split_clauses
from app.etl.grounding import ungrounded
from app.etl.links import Link
from app.etl.relevance import rank_texts
from app.shared import Citation, Page
from tests.tender_text import CHAPTER_I, ITEM_18, tender_pages

# Less than the sample tender with its labels, so the search has to choose.
SMALL = 1_100
BOND_CHAIN = ["I/18.1", "I/18.2", "I/18.8", "II/E-CDNT 18.2"]


def test_references_are_followed_from_the_start_and_a_pair_costs_no_hop() -> None:
    reached = build_graph(tender_pages()).spread({"I/18.1": 1.0}, max_hops=2, decay=0.5)

    assert {clause_id: reach.score for clause_id, reach in reached.items()} == {
        "I/18.1": 1.0, "I/18.8": 0.5, "I/18.2": 0.25, "II/E-CDNT 18.2": 0.25,
    }
    assert [(link.source, link.target, link.kind) for link in reached["II/E-CDNT 18.2"].trail] == [
        ("I/18.1", "I/18.8", "REFERS_TO"),
        ("I/18.8", "I/18.2", "REFERS_TO"),
        ("I/18.2", "II/E-CDNT 18.2", "PAIRS_WITH"),
    ]


def test_the_hop_limit_stops_the_walk() -> None:
    reached = build_graph(tender_pages()).spread({"I/18.1": 1.0}, max_hops=1, decay=0.5)

    assert list(reached) == ["I/18.1", "I/18.8"]


def test_a_ring_of_references_ends_and_an_unknown_start_is_ignored() -> None:
    clauses = split_clauses([Page(page=1, text="E-CDNT 1 | Một.\nE-CDNT 2 | Hai.")])
    first, second = (clause.id for clause in clauses)
    ring = [Link(first, second, "REFERS_TO", 1, "a"), Link(second, first, "REFERS_TO", 1, "b")]

    reached = Graph(clauses, ring).spread({first: 1.0, "missing": 1.0}, max_hops=5, decay=0.5)

    assert {clause_id: reach.score for clause_id, reach in reached.items()} == {first: 1.0, second: 0.5}


def test_a_short_tender_is_sent_whole() -> None:
    graph = build_graph(tender_pages())

    found = retrieve("Bảo hành bao lâu?", graph, max_chars=100_000)

    assert [hit.found_by for hit in found.hits] == ["ALL"] * len(graph.clauses)


def test_words_find_one_clause_and_references_bring_the_rest_of_the_rule() -> None:
    # Only 18.1 speaks of "tín dụng". The clauses it leads to share no word with the question.
    found = retrieve("tín dụng", build_graph(tender_pages()), SMALL)

    assert [hit.clause.id for hit in found.hits] == BOND_CHAIN
    assert [hit.found_by for hit in found.hits] == ["TEXT", "LINK", "LINK", "LINK"]
    assert [link.quote for link in found.hits[2].trail] == ["Mục 18.8 E-CDNT"]


def test_a_clause_named_in_the_question_is_found_by_its_number() -> None:
    found = retrieve("Mục 18.8 quy định gì?", build_graph(tender_pages()), SMALL)

    by_id = {hit.clause.id: hit.found_by for hit in found.hits}
    assert by_id["I/18.8"] == "NUMBER"
    # "Mục 18.2" in a question means both the instruction and the row of the data sheet.
    named = retrieve("Mục 18.2 ghi gì?", build_graph(tender_pages()), SMALL)
    assert {hit.clause.id for hit in named.hits if hit.found_by == "NUMBER"} == {"I/18.2", "II/E-CDNT 18.2"}


def test_hits_stay_within_the_budget_and_in_reading_order() -> None:
    graph = build_graph(tender_pages())

    found = retrieve("bảo đảm dự thầu có giá trị bao nhiêu", graph, 500, terms="giá trị bảo đảm dự thầu")

    assert 0 < sum(len(page.text) for page in labelled_pages(found)) <= 500
    positions = [graph.position(hit.clause.id) for hit in found.hits]
    assert positions == sorted(positions)


def test_a_question_that_matches_nothing_finds_nothing() -> None:
    assert retrieve("zzz qqq", build_graph(tender_pages()), SMALL).hits == ()
    assert retrieve("zzz", build_graph([]), SMALL).hits == ()
    assert rank_texts("zzz", []) == []


def test_the_model_sees_labels_but_only_clause_text_can_be_quoted() -> None:
    found = retrieve("tín dụng", build_graph(tender_pages()), SMALL)

    sent = labelled_pages(found)
    # 18.1 runs over two pages. The row of page 40 comes right after 18.2, the instruction it fills in.
    assert [page.page for page in sent] == [17, 18, 18, 40, 20]
    assert sent[3].text.startswith(f"{LABEL}Chương II. BẢNG DỮ LIỆU ĐẤU THẦU > E-CDNT 18.2\nE-CDNT 18.2 | ")
    assert sent[4].text.split("\n")[0] == f"{LABEL}{CHAPTER_I} > {ITEM_18} > 18.8"
    assert all(LABEL not in part.text for part in quotable_parts(found))
    assert [part.page for part in quotable_parts(found)] == [17, 18, 18, 20, 40]


def test_a_question_can_name_a_whole_item_a_heading_of_a_chapter_or_spell_without_accents() -> None:
    graph = build_graph(tender_pages())

    def named(question: str) -> set[str]:
        return {hit.clause.id for hit in retrieve(question, graph, SMALL).hits if hit.found_by == "NUMBER"}

    assert named("Mục 18 E-CDNT quy định gì?") >= {"I/18.1", "I/18.2", "I/18.3", "I/18.8"}
    assert named("muc 18.8 noi gi") == {"I/18.8"}
    # Chương III has headings, so "Mục 2" there is not item 2 of the instructions.
    assert named("Mục 2 Chương III nói gì?") == {"III/p50#1"}


def test_a_clause_cut_out_of_a_sentence_cannot_be_quoted_without_the_negation_before_it() -> None:
    filler = "Quy định chung về việc nộp hồ sơ dự thầu qua mạng của nhà thầu tham dự. " * 30
    text = "\n".join([filler[: PACK_CHARS - 40].strip() + " nhà thầu không", "được nộp phương án kỹ thuật thay thế."])
    found = retrieve("phương án kỹ thuật thay thế", build_graph([Page(page=5, text=text)]), 100_000)
    dropped = Citation(page=5, quote="được nộp phương án kỹ thuật thay thế")
    whole = Citation(page=5, quote="không được nộp phương án kỹ thuật thay thế")

    assert [hit.clause.text for hit in found.hits][-1] == "được nộp phương án kỹ thuật thay thế."
    assert ungrounded([dropped, whole], quotable_parts(found)) == [dropped]


def test_a_clause_on_the_way_that_does_not_fit_is_kept_apart_so_the_way_can_be_shown() -> None:
    long = "Nội dung rất dài về trình tự thực hiện. " * 40
    text = "\n".join([
        CHAPTER_I,
        "1. Phạm vi | 1.1. Phạm vi gói thầu theo Mục 2.1 E-CDNT.",
        f"2. Trình tự | 2.1. {long}Xem tiếp Mục 3.1 E-CDNT.",
        "3. Kết quả | 3.1. Kết quả được công bố trên Hệ thống.",
    ])

    found = retrieve("phạm vi", build_graph([Page(page=1, text=text)]), 400)

    assert [(hit.clause.number, hit.found_by) for hit in found.hits] == [("1.1", "TEXT"), ("3.1", "LINK")]
    assert [(hit.clause.number, hit.found_by) for hit in found.skipped] == [("2.1", "LINK")]


def test_labels_count_when_deciding_whether_the_whole_tender_is_sent() -> None:
    graph = build_graph(tender_pages())
    text_only = sum(len(clause.text) for clause in graph.clauses)

    assert not sends_whole(graph, text_only)
    assert sends_whole(graph, text_only + 2_000)


def test_words_that_only_end_in_muc_do_not_name_a_clause() -> None:
    graph = build_graph(tender_pages())

    def named(question: str) -> set[str]:
        return {hit.clause.id for hit in retrieve(question, graph, SMALL).hits if hit.found_by == "NUMBER"}

    for word in ("Danh", "hạng", "chuyên", "tiểu", "đề", "hang"):
        assert named(f"{word} mục 18 máy tính có yêu cầu gì?") == set()
    both = {"I/18.2", "I/18.8", "II/E-CDNT 18.2"}
    assert named("Mục 18.2 và 18.8 quy định gì?") == both
    assert named("muc 18.2, 18.8 noi gi") == both
    assert named(unicodedata.normalize("NFD", "Mục 18.8 nói gì?")) == {"I/18.8"}
    assert named("Mục 18.8 và 17 ngày nữa thì sao?") == {"I/18.8"}



def test_a_match_below_the_seeds_still_brings_the_other_half_of_its_rule(monkeypatch) -> None:
    # No seeds, so nothing is reached by following references: every match is one that only fills the room left.
    monkeypatch.setattr(retrieval, "SEEDS", 0)
    graph = build_graph(tender_pages())

    found = retrieve("Thời hạn có hiệu lực của E-HSDT", graph, SMALL)

    hits = {hit.clause.id: hit for hit in found.hits}
    row = hits["II/E-CDNT 17.1"]
    assert "I/17.1" in hits and hits["I/17.1"].found_by == "TEXT"
    assert row.found_by in ("TEXT", "LINK")
    assert row.found_by == "TEXT" or [(link.source, link.kind) for link in row.trail] == [("I/17.1", "PAIRS_WITH")]


def test_the_other_half_is_sent_right_after_its_match_and_not_at_its_own_lower_rank() -> None:
    graph = build_graph(tender_pages())

    listed = retrieval._with_other_halves(["I/18.2", "I/17.1", "II/E-CDNT 18.2"], graph, taken={"II/E-CDNT 17.1"})

    # The row of 18.2 matched by itself, so it has no trail, but it is pulled up to follow its instruction.
    assert list(listed) == ["I/18.2", "II/E-CDNT 18.2", "I/17.1"]
    assert listed["II/E-CDNT 18.2"] == ()
    without_own_match = retrieval._with_other_halves(["I/18.2"], graph, taken=set())
    assert [link.kind for link in without_own_match["II/E-CDNT 18.2"]] == ["PAIRS_WITH"]
