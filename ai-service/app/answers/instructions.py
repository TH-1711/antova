"""What the model is told, and how much of the tender it gets. Shared by the page search and the clause search."""

from app.embedding.retrieve import LABEL

# Khoảng 10 trang HSMT. Cả bộ dài gấp nhiều lần giới hạn của mô hình và tốn token cho mỗi câu hỏi.
MAX_PAGES_CHARS = 24_000

INSTRUCTIONS = (
    "Trả lời question dựa trên pages (các trang HSMT liên quan nhất, có thể không phải toàn bộ) và context "
    "(yêu cầu đã trích, năng lực công ty). "
    "Dưới 200 từ, không dùng Markdown. citations chép nguyên văn câu làm căn cứ và số trang, lấy từ pages "
    "hoặc requirements. Câu chào hay câu không hỏi về hồ sơ thì đặt found là false và trả lời ngắn gọn. "
    "Không có căn cứ nào thì đặt found là false, citations rỗng, nói là "
    "chưa tìm thấy trong các trang đã đọc, không kết luận HSMT không có, và nói cần thêm tài liệu gì."
)
# Added for the clause search only, where each clause comes under a line that names it.
CLAUSE_NOTE = (
    f" Dòng bắt đầu bằng {LABEL.strip()} là tên điều khoản do hệ thống thêm, không chép vào quote."
    " Dòng E-CDNT của Bảng dữ liệu đấu thầu (E-BDL) ghi giá trị riêng của gói thầu này cho Mục cùng số ở Chương I:"
    " Mục nào nói theo quy định tại E-BDL thì trả lời bằng dòng E-CDNT đó và dẫn cả dòng đó."
    " Chỗ ghi Hệ thống trích xuất từ E-TBMT hoặc để trống nghĩa là giá trị nằm ở thông báo mời thầu, không nằm"
    " trong HSMT: khi đó found vẫn là true, nói rõ điều đó, dẫn dòng ấy, và trả lời phần còn lại của câu hỏi."
)
# Added only when old lost bids are sent along, for a question about experience.
CASE_NOTE = (
    " lossCases là các ca trượt thầu cũ, không phải nội dung của HSMT này. Câu hỏi về kinh nghiệm thì trả lời"
    " dựa trên các ca đó, nêu tên ca và bài học, và ghi id các ca đã dùng vào caseIds. Không chép chữ của ca trượt"
    " vào citations. Dùng một ca thì found là true dù citations rỗng. Không ca nào liên quan thì nói rõ và để caseIds rỗng."
)
