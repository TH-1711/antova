"""Soạn nháp nhận ca trượt làm bài học, nhưng không được lấy làm căn cứ."""

from app.drafts import service
from app.drafts.schemas import DraftOutput, DraftRequest
from app.shared import Citation

QUOTE = "Có quy mô tối thiểu"
CASE = {"id": "c1", "title": "Ca A", "category": "Phần mềm", "reason": "Thiếu", "lesson": "Đối chiếu kỹ"}


class FakeLlm:
    def ask(self, system, subject, output):
        self.system = system
        self.sent = subject.model_dump(by_alias=True)
        return DraftOutput(content="Nội dung", citations=[Citation(page=1, quote=QUOTE)])


def request(**extra):
    requirement = {"name": "Hợp đồng", "condition": ">= 900 triệu", "page": 1, "quote": QUOTE, "severity": "Gây loại"}
    tender = {"code": "IB1", "name": "Gói A", "investor": "Sở B", "category": "Phần mềm"}
    context = {"tender": tender, "requirements": [requirement], "capabilities": []}
    return DraftRequest.model_validate({"kind": "COVER_LETTER", "context": context, **extra})


def test_ca_truot_duoc_gui_kem_loi_dan():
    llm = FakeLlm()

    service.write(request(lossCases=[CASE]), llm)

    assert llm.sent["lossCases"][0]["lesson"] == "Đối chiếu kỹ"
    assert "lossCases" in llm.system


def test_khong_co_ca_truot_thi_khong_doi_gi():
    llm = FakeLlm()

    service.write(request(), llm)

    assert "lossCases" not in llm.sent
    assert "lossCases" not in llm.system
