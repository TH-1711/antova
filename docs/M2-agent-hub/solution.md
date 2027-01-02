# AI Hub theo phòng ban và Agent Builder

Chốt ngày 02/01/2027, sửa cùng ngày để mỗi gói có Hub riêng, xem [ke-hoach-hub-theo-goi.md](ke-hoach-hub-theo-goi.md). Luồng: [sequence.md](sequence.md). Bản phác thảo giao diện: https://claude.ai/artifact/XAmMqk8gUu1h9bo1wjaKsA

Nguồn nghiệp vụ: [tong-hop-dau-thau.html](../tong-hop-dau-thau.html). Bản này thay phần "bốn agent cố định" và "ba mục soạn tay" trong [api-agent-soan-ho-so.md](../api-agent-soan-ho-so.md).

## Định vị

ANTOVA không thay Jira. ANTOVA biến hồ sơ mời thầu thành đúng việc cho đúng phòng ban, kèm căn cứ và bản chuẩn bị sẵn, rồi kiểm kết quả trước khi ghép hồ sơ. Chia việc trong phòng vẫn ở công cụ công ty đang dùng.

## Agent

- Mỗi phòng ban đúng một agent. Có sẵn 8 phòng: Pháp chế, Tài chính, Kinh doanh, Mua hàng, Nhân sự, Kho thiết bị, Kỹ thuật, Quản lý dự án. Admin thêm, sửa, tắt được.
- Cấu hình: tên, icon, mô tả nghiệp vụ, action (A02 đến A09), dữ liệu được đọc, rule, workflow, tool, người phụ trách chính, bật hoặc tắt.
- Cấu hình ở `/ai-hub/agents` là **mẫu của công ty**. Tạo Hub cho một gói thì chép mẫu ra bản riêng của gói, sửa mẫu không đổi Hub đang có. Hỏi phòng ban vẫn dùng mẫu.
- Mỗi gói chọn phòng tham gia theo ba mẫu đội: ICT/SI đầy đủ, Mua sắm hàng hóa (không Nhân sự), Dịch vụ kỹ thuật (không Tài chính). Bớt hay thêm phòng được, kể cả sau khi chạy. Thay đổi áp dụng từ lần chạy sau.
- Workflow chọn từ bước có sẵn: đọc yêu cầu, tra kho, dùng tool, hỏi nếu thiếu, đề xuất giao phòng khác, soạn, tự soi, nộp duyệt. Hai bước cuối bị khóa. Không vẽ nhánh.
- Tool chọn từ danh mục trong code: tra kho năng lực, kiểm giấy sắp hết hạn, xếp hạng hợp đồng tương tự, tìm ca trượt, hỏi HSMT, đề xuất task cho phòng khác, gửi mail. Không có tool ngoài.
- Rule khóa: không bịa căn cứ, không xem giá, không tự duyệt.
- A10 (giá): tải bảng giá lên, AI không đọc. Quyền xem cấp theo từng gói, Bid Manager luôn xem được. A11, A12 thuộc Bid Manager.
- Số liệu chung: Bid Manager chốt các mục năng lực dùng cho gói, AI của gói chỉ nhận các mục đó.

## Task

- Ở cấp phòng ban, thuộc một gói thầu. Không chia task con cho từng người, không sprint, không kanban nội bộ.
- Trường: tên, mô tả, action (có thể trống), người giao, phòng nhận, hạn, task cha. Mỗi task có một luồng thảo luận.
- Trạng thái: Chờ chạy, Đang làm, Chờ trả lời, Chờ duyệt, Đã đóng, Đang kẹt, Lỗi, Hết hiệu lực.
- AI Manager hoặc agent chỉ **đề xuất** task. Bid Manager xem lại rồi gửi cả loạt một lần, tối đa 4 agent chạy cùng lúc. Task phát sinh gửi từng cái, do người đại diện bên giao duyệt.
- Task do agent giao thì trưởng phòng của agent giao duyệt kết quả. Task cha đóng được khi mọi task liên quan đã duyệt. Tối đa 2 tầng, không giao ngược, tối đa 3 task con.
- Agent phòng nhận chuẩn bị gói việc: checklist, bản nháp, bằng chứng, thứ còn thiếu. Người làm sửa hoặc tải kết quả lên.
- Mỗi task soạn tối đa một mục hồ sơ. Để trống khi giao được, người làm chọn sau, tới lúc duyệt thì phải chọn hoặc ghi không đưa vào hồ sơ.
- Mỗi lần chạy lưu cấu hình, số liệu và kết quả. Chạy lại bằng tay được, kể cả task đã duyệt.
- Duyệt: Phù hợp (đóng), Yêu cầu chỉnh sửa (AI viết lại theo ghi chú), Không phù hợp (Đang kẹt).
- Gửi task kèm mail cho người phụ trách. **Người khác viết phần gửi mail**, ở đây chỉ để chỗ gọi, mock và ghi `TODO`.

## Quyền

Vai: Bid Manager (là admin), trưởng phòng, nhân viên. Trưởng phòng và nhân viên thuộc một phòng.

| Việc | Bid Manager | Trưởng phòng | Nhân viên |
|---|---|---|---|
| Tạo phòng, người dùng, agent | Được | Không | Không |
| Sửa agent mẫu | Mọi agent | Agent phòng mình | Không |
| Tạo Hub, chọn phòng và người đại diện | Được | Không | Không |
| Sửa agent trong một gói | Mọi agent | Khi là người đại diện ở gói đó | Khi là người đại diện ở gói đó |
| Giao task | Mọi phòng | Từ phòng mình sang phòng khác | Chỉ đề xuất từ chat |
| Duyệt, trả lại | Task mình giao, mọi task khi cần | Task phòng mình giao | Không |
| Trả lời, sửa nháp | Mọi task | Task phòng mình | Task phòng mình |
| Xem | Tất cả | Phòng mình và task mình giao | Phòng mình |

Mỗi agent trong mỗi gói có một người đại diện thuộc phòng đó, không chọn thì là trưởng phòng. Người này sửa cấu hình agent của mình trong gói, duyệt task phòng mình giao và nhận mail. Gói khác có thể là người khác. Gói chưa tạo Hub dùng người phụ trách ghi ở mẫu.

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

- `/ai-hub` là danh sách Hub của mọi gói đã tham gia. `/ai-hub/:bidId` là Hub của một gói.
- Trang một Hub: AI Manager ở trên, agent các phòng bên dưới, icon cho việc đang làm (tool, database, thảo luận, soạn), agent gặp vấn đề có cảnh báo.
- Thư viện agent mẫu ở `/ai-hub/agents`.
- Bỏ ba mục soạn tay. Bản đã duyệt vẫn lưu vào bảng `draft`, gắn với một mục trong danh mục hồ sơ của gói. Cổng duyệt, khóa và zip tính theo danh mục đó. Gói chưa tạo Hub giữ ba mục cũ.
- Thêm token màu cho từng phòng. Không gradient, không đổ bóng.

## Để sau

Gửi mail thật, người dự phòng, chia việc trong phòng, tool ngoài, nhiều Bid Manager, tự tạo mẫu đội.

## Còn mở

- Phần nào cần có trong video nộp bài.
- Đăng ký, mã mời hiện chỉ có `ADMIN` và `STAFF`: cách gán phòng và vai cho tài khoản đang có chưa bàn.
