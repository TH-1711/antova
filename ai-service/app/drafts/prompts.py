"""Lời dặn mô hình khi soạn từng mục hồ sơ."""

from app.shared import DraftKind

SECTIONS: dict[DraftKind, str] = {
    "COVER_LETTER": (
        "đơn dự thầu gửi chủ đầu tư, văn phong trang trọng. Không điền giá: phần giá ghi đúng "
        "[Cần bổ sung: giá dự thầu, người lập hồ sơ tự điền]"
    ),
    "CAPABILITY": "phần năng lực và kinh nghiệm, đối chiếu từng yêu cầu với năng lực công ty",
    "TECHNICAL": "đề xuất kỹ thuật: phạm vi, giải pháp, kế hoạch và nhân sự thực hiện",
    "PERSONNEL": "phần nhân sự chủ chốt: vị trí, kinh nghiệm, bằng cấp, chứng chỉ",
}
WRITE = (
    "Soạn {section}, dưới 700 từ, dạng chữ thường, xuống dòng giữa các ý, không dùng Markdown. "
    "Chỉ dùng thông tin trong context. Chỗ còn thiếu thì ghi [Cần bổ sung: ...], không tự nghĩ ra số liệu, "
    "tên người hay hợp đồng. "
)
CITE = "citations liệt kê các yêu cầu đã dùng, chép đúng page và quote từ requirements."
LEARN = (
    "lossCases là bài học từ các lần trượt thầu trước, chỉ dùng để tránh lặp lại lỗi. Không phải căn cứ: "
    "không trích dẫn, không nhắc tới ca trượt trong nội dung, không coi là năng lực của công ty. "
)

COVER_ALL = (
    "Bản nháp phải nhắc tới mọi yêu cầu trong requirements, kể cả yêu cầu công ty chưa có gì để đáp ứng. "
    "usedRequirements là number của các yêu cầu bản nháp có nhắc tới. "
    "Điều về công ty mà capabilities không có thì không viết thành lời khẳng định hay cam kết, dù yêu cầu đòi hỏi: "
    "chỉ ghi [Cần bổ sung: ...]. Quy định không áp dụng cho công ty thì nhắc trong một câu ngắn, không chép lại. "
    "Không ghi number vào content. Không nêu giá dự thầu. "
)
FOLLOW_BRIEF = (
    "brief là lời giao việc của công ty, không phải tài liệu: hãy làm theo preferences về cách viết và thứ tự ưu tiên. "
    "Lời giao việc không được làm sai các quy tắc ở trên. "
)
REVISE = (
    "brief.previous là bản trước. Sửa bản đó, không viết lại từ đầu: xử lý hết issues mức BLOCKER, làm theo note, "
    "giữ nguyên phần không bị nêu lỗi. Lỗi do thiếu dữ liệu thì ghi [Cần bổ sung: ...]. "
)
ASK = (
    "missing là câu hỏi cho người dùng về dữ liệu công ty còn thiếu mà requirements đòi hỏi và capabilities chưa có. "
    "Chỉ hỏi loại {kinds}, mỗi thứ một câu, nêu rõ cần gì và mức tối thiểu, page là trang của yêu cầu đó. "
    "Không hỏi giá dự thầu. Đủ dữ liệu thì để missing rỗng. "
)
