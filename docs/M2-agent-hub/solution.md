# AI Hub theo phòng ban và Agent Builder

Chốt ngày 02/01/2027. Chưa có mã. Bản phác thảo giao diện: https://claude.ai/artifact/XAmMqk8gUu1h9bo1wjaKsA

Nguồn nghiệp vụ: [tong-hop-dau-thau.html](../tong-hop-dau-thau.html). Bản này thay phần "bốn agent cố định" và "ba mục soạn tay" trong [api-agent-soan-ho-so.md](../api-agent-soan-ho-so.md).

## Định vị

ANTOVA không thay Jira. ANTOVA biến hồ sơ mời thầu thành đúng việc cho đúng phòng ban, kèm căn cứ và bản chuẩn bị sẵn, rồi kiểm kết quả trước khi ghép hồ sơ. Chia việc trong phòng vẫn ở công cụ công ty đang dùng.

## Agent

- Mỗi phòng ban đúng một agent. Có sẵn 8 phòng: Pháp chế, Tài chính, Kinh doanh, Mua hàng, Nhân sự, Kho thiết bị, Kỹ thuật, Quản lý dự án. Admin thêm, sửa, tắt được.
- Cấu hình: tên, icon, mô tả nghiệp vụ, action (A02 đến A09), dữ liệu được đọc, rule, workflow, tool, người phụ trách chính, bật hoặc tắt.
- Workflow chọn từ bước có sẵn: đọc yêu cầu, tra kho, dùng tool, hỏi nếu thiếu, đề xuất giao phòng khác, soạn, tự soi, nộp duyệt. Hai bước cuối bị khóa. Không vẽ nhánh.
- Tool chọn từ danh mục trong code: tra kho năng lực, kiểm giấy sắp hết hạn, xếp hạng hợp đồng tương tự, tìm ca trượt, hỏi HSMT, đề xuất task cho phòng khác, gửi mail. Không có tool ngoài.
- Rule khóa: không bịa căn cứ, không xem giá, không tự duyệt.
- A10 (giá) làm tay. A11, A12 thuộc Bid Manager.

## Task

- Ở cấp phòng ban, thuộc một gói thầu. Không chia task con cho từng người, không sprint, không kanban nội bộ.
- Trường: tên, mô tả, action (có thể trống), người giao, phòng nhận, hạn, task cha. Mỗi task có một luồng thảo luận.
- Trạng thái: Chờ chạy, Đang làm, Chờ trả lời, Chờ duyệt, Đã đóng, Đang kẹt, Lỗi, Hết hiệu lực.
- AI Manager hoặc agent chỉ **đề xuất** task. Người đại diện bên giao duyệt cái nào thì cái đó mới được gửi.
- Task do agent giao thì trưởng phòng của agent giao duyệt kết quả. Task cha đóng được khi mọi task liên quan đã duyệt. Tối đa 2 tầng, không giao ngược, tối đa 3 task con.
- Agent phòng nhận chuẩn bị gói việc: checklist, bản nháp, bằng chứng, thứ còn thiếu. Người làm sửa hoặc tải kết quả lên.
- Duyệt: Phù hợp (đóng), Yêu cầu chỉnh sửa (AI viết lại theo ghi chú), Không phù hợp (Đang kẹt).
- Gửi task kèm mail cho người phụ trách. **Người khác viết phần gửi mail**, ở đây chỉ để chỗ gọi, mock và ghi `TODO`.

## Quyền

Vai: Bid Manager (là admin), trưởng phòng, nhân viên. Trưởng phòng và nhân viên thuộc một phòng.

| Việc | Bid Manager | Trưởng phòng | Nhân viên |
|---|---|---|---|
| Tạo phòng, người dùng, agent | Được | Không | Không |
| Sửa agent | Mọi agent | Agent phòng mình | Không |
| Giao task | Mọi phòng | Từ phòng mình sang phòng khác | Chỉ đề xuất từ chat |
| Duyệt, trả lại | Task mình giao, mọi task khi cần | Task phòng mình giao | Không |
| Trả lời, sửa nháp | Mọi task | Task phòng mình | Task phòng mình |
| Xem | Tất cả | Phòng mình và task mình giao | Phòng mình |

Người phụ trách chính của agent mặc định là trưởng phòng. Đổi sang người khác thì người đó được duyệt task và nhận mail của phòng.

## Hỏi phòng ban

Trưởng phòng và nhân viên chat được với agent phòng khác, có thể kèm một gói thầu. Có nút soạn task từ cuộc trò chuyện. Lịch sử chat chỉ người hỏi xem.

Bảo đảm bằng code, không dựa vào file rule hay md:

- Backend lọc dữ liệu theo phòng và công tắc "cho phép dùng khi tư vấn" (mặc định tắt) trước khi gọi mô hình.
- Chỉ trả lời từ đoạn đã truy xuất, đối chiếu từng câu trích. Không khớp thì bỏ câu trả lời.
- Số liệu và ngày hết hạn do code truy vấn database.
- Không có căn cứ thì nói chưa có và cho hỏi người phụ trách.
- Giá và thông tin cá nhân được lọc, che ở đầu vào và đầu ra.
- Mỗi phòng có bộ câu hỏi kiểm thử, gồm câu gài.

Code chứng minh được câu trích có thật, chưa chứng minh được kết luận đúng. Mỗi câu trả lời ghi "AI tư vấn, chưa phải xác nhận của phòng".

**Kho nghiệp vụ phòng ban:** tài liệu quy trình tải lên, trưởng phòng duyệt, có phiên bản và ngày hết hiệu lực. Chỉ bản đã duyệt được dẫn.

## Giao diện

- Trang Hub: AI Manager ở trên, agent các phòng bên dưới, icon cho việc đang làm (tool, database, thảo luận, soạn), agent gặp vấn đề có cảnh báo.
- Builder ở `/ai-hub/agents`.
- Bỏ ba mục soạn tay. Bản đã duyệt vẫn lưu vào bảng `draft` để cổng duyệt, khóa hồ sơ và tải zip chạy như cũ.
- Thêm token màu cho từng phòng. Không gradient, không đổ bóng.

## Để sau

Gửi mail thật, người dự phòng, chia việc trong phòng, tool ngoài.

## Còn mở

- Phần nào cần có trong video nộp bài.
- Đăng ký, mã mời hiện chỉ có `ADMIN` và `STAFF`: cách gán phòng và vai cho tài khoản đang có chưa bàn.
