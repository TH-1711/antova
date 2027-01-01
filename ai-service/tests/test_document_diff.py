"""HSMT sửa đổi: chỉ mục đổi được đọc lại, mục không đổi giữ nguyên kể cả khi sang trang khác."""

from app.diffs.schemas import DiffRequest
from app.diffs.service import diff

OLD = [{"page": 1, "text": "Doanh thu tối thiểu 5 tỷ đồng\nBảo đảm dự thầu 50 triệu đồng"}]
TURNOVER = "Doanh thu tối thiểu 5 tỷ đồng"
SECURITY = "Bảo đảm dự thầu 50 triệu đồng"


def run(after, quotes=(TURNOVER, SECURITY)):
    return diff(DiffRequest(before=OLD, after=after, quotes=list(quotes)))


def test_chi_muc_doi_duoc_doc_lai():
    result = run([{"page": 1, "text": "Doanh thu tối thiểu 7 tỷ đồng\n" + SECURITY}])

    assert [page.text for page in result.changed_pages] == ["Doanh thu tối thiểu 7 tỷ đồng"]
    assert result.kept_pages == [None, 1]
    assert {change.status for change in result.changes} == {"ADDED", "REMOVED"}


def test_sang_trang_khac_thi_khong_tinh_la_doi():
    result = run([{"page": 1, "text": "Lời nói đầu"}, {"page": 2, "text": OLD[0]["text"]}])

    assert result.kept_pages == [2, 2]
    assert [change.label for change in result.changes] == ["Lời nói đầu"]


def test_muc_co_so_doi_thi_ghi_la_da_doi():
    before = [{"page": 1, "text": "Mục 1. Yêu cầu\nE-CDNT 18.2 Hiệu lực 120 ngày"}]
    after = [{"page": 1, "text": "Mục 1. Yêu cầu\nE-CDNT 18.2 Hiệu lực 150 ngày"}]

    result = diff(DiffRequest(before=before, after=after, quotes=["Hiệu lực 120 ngày"]))

    assert [change.status for change in result.changes] == ["CHANGED"]
    assert result.kept_pages == [None]


def test_khong_doi_gi_thi_khong_co_gi_de_doc():
    result = run(OLD)

    assert (result.changes, result.changed_pages, result.kept_pages) == ([], [], [1, 1])


def test_cau_trich_khong_co_o_ban_nao_thi_khong_ket_luan_la_doi():
    assert run([{"page": 1, "text": "Khác hẳn"}], ["Dữ liệu minh họa"]).kept_pages == [0]
