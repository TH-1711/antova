"""A small tender in the shape the PDF reader gives: one line per paragraph or table row, cells split by " | "."""

from app.shared import Page

CHAPTER_I = "Chương I. CHỈ DẪN NHÀ THẦU"
ITEM_18 = "18. Bảo đảm dự thầu"

PAGE_17 = "\n".join([
    CHAPTER_I,
    "17. Thời hạn có hiệu lực của E-HSDT | 17.1. E-HSDT có hiệu lực không ngắn hơn thời hạn quy định tại E-BDL. "
    "17.2. Trường hợp cần thiết, Chủ đầu tư có thể đề nghị gia hạn hiệu lực.",
    f"{ITEM_18} | 18.1. Khi tham dự thầu qua mạng, nhà thầu phải thực hiện biện pháp bảo đảm dự thầu trước thời điểm "
    "đóng thầu. Trường hợp giá trị bảo đảm dự thầu nhỏ hơn 50 triệu đồng thì thực hiện theo quy định tại "
    "Mục 18.8 E-CDNT.",
])
PAGE_18 = (
    "| Thư bảo lãnh phải do tổ chức tín dụng trong nước phát hành. 18.2. Giá trị, đồng tiền và thời gian có hiệu lực "
    "của bảo đảm dự thầu được quy định cụ thể tại E-BDL. 18.3. Bảo đảm dự thầu được coi là không hợp lệ khi có giá trị "
    "thấp hơn so với yêu cầu quy định tại Mục 18.2 E-CDNT."
)
PAGE_20 = "\n".join([
    "| 18.8. Đối với gói thầu có giá trị bảo đảm dự thầu theo quy định tại Mục 18.2 E-CDNT nhỏ hơn 50 triệu đồng, "
    "nhà thầu không phải đính kèm thư bảo lãnh mà phải cam kết trong đơn dự thầu.",
    "19. Thời điểm đóng thầu | 19.1. Thời điểm đóng thầu là thời điểm quy định tại E-TBMT.",
])
PAGE_40 = "\n".join([
    "Chương II. BẢNG DỮ LIỆU ĐẤU THẦU",
    "E-CDNT 17.1 | Thời hạn hiệu lực của E-HSDT là: ≥ 60 ngày, kể từ ngày có thời điểm đóng thầu.",
    "E-CDNT 18.2 | Nội dung bảo đảm dự thầu: - Giá trị bảo đảm dự thầu: [Hệ thống trích xuất từ E-TBMT]. "
    "- Thời gian có hiệu lực của bảo đảm dự thầu: [Hệ thống trích xuất từ E-TBMT].",
    "E-CDNT 31.1 | Điều kiện xét duyệt trúng thầu theo Mục 40.2 E-CDNT.",
])
PAGE_50 = "\n".join([
    "Chương III. TIÊU CHUẨN ĐÁNH GIÁ E-HSDT",
    "Mục 2. Tiêu chuẩn đánh giá về năng lực và kinh nghiệm",
    "3.2 | Doanh thu bình quân hằng năm của 03 năm tài chính gần nhất có giá trị tối thiểu là 1.900.000.000 VND. "
    "| Mẫu số 08",
    "4 | Nhà thầu đã hoàn thành tối thiểu 01 hợp đồng tương tự có quy mô tối thiểu 900.000.000 VND.",
])


def tender_pages() -> list[Page]:
    texts = {17: PAGE_17, 18: PAGE_18, 20: PAGE_20, 40: PAGE_40, 50: PAGE_50}
    return [Page(page=number, text=text) for number, text in texts.items()]
