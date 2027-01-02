# M1-06: Nhật ký GO, NO GO và xếp hạng theo lý do

Sequence diagram: [sequence.md](sequence.md).

## Bài toán

NO GO trước đây lưu trong `localStorage`: đổi máy là mất, đồng nghiệp không thấy, và không có lý do. Task này chuyển NO GO lên máy chủ kèm lý do người dùng tự gõ, và giữ lại mọi lần đổi ý. AI đọc câu lý do ở nền, gói tương tự lần sau được xếp thấp hơn, kèm lời giải thích.

## Endpoint

Mọi endpoint cần token. Công ty và người quyết định lấy từ token. ADMIN và STAFF dùng như nhau.

| Endpoint | Việc |
|---|---|
| `POST /api/v1/tenders/{id}/no-go` | Ghi NO GO, body `{"reason": "..."}`. Lý do tối đa 1000 ký tự, được để trống. Trả 201 |
| `DELETE /api/v1/tenders/{id}/no-go` | Bỏ NO GO, trả 204. Không có NO GO thì không ghi gì |
| `GET /api/v1/tenders/{id}/decisions` | 20 dòng nhật ký mới nhất của gói, mới nhất trước |
| `GET /api/v1/no-go-tenders` | Các gói đang NO GO, có phân trang |
| `GET /api/v1/preference-signals` | Những điều AI hiểu và đang đổi thứ hạng, tối đa 200 |
| `DELETE /api/v1/preference-signals/{id}` | Xóa một điều hiểu sai, trả 204. Của công ty khác thì 404 |

`GET /api/v1/tenders` và `GET /api/v1/tenders/{id}/match` có thêm `preference: {points, reasons}`.

Gói đang soạn hồ sơ hoặc đã nộp mà chọn NO GO thì trả `409 bid_joined`.

## Bảng `tender_decision` (changeset 025)

Mỗi lần quyết định là một dòng: công ty, gói, người quyết định, `choice`, `reason`, thời điểm. Quyết định hiện tại là dòng mới nhất của gói.

| `choice` | Khi nào ghi |
|---|---|
| `NO_GO` | Người dùng chọn Không tham gia |
| `GO` | Gói chuyển sang Đang soạn |
| `UNDO` | Bỏ NO GO, lùi gói về Đã lưu, xóa gói khỏi Quản lý dự thầu, hoặc lưu lại một gói đang NO GO |

## AI đọc lý do

Chỉ chạy khi có lý do. Backend lưu NO GO xong mới gọi `POST /v1/reason-readings` của ai-service ở nền, nên AI chậm hay lỗi không ảnh hưởng NO GO. AI trả về loại lý do và phần câu gốc nói lên điều đó. Địa bàn, lĩnh vực, giá nào thì backend lấy từ gói thầu, AI không được tự điền.

| Loại | Đổi thứ hạng |
|---|---|
| `CATEGORY`, `PROVINCE`, `INVESTOR`, `PRICE_LOW`, `PRICE_HIGH` | Có |
| `CAPABILITY` (thiếu năng lực), `TEMPORARY` (đang bận), `OTHER` | Không, chỉ lưu |

Chế độ `mock` dò từ khóa và ghi nhãn dữ liệu mẫu. Khi `ANTOVA_LLM_TOVABOT=smartbot` thì SmartBot đọc. Câu lý do là dữ liệu của công ty: mọi số tiền viết bằng số kèm đơn vị (cả `1tỷ75`, `950 củ`, khoảng giá), mọi tỷ lệ phần trăm, số điện thoại và số tài khoản được che trước khi gửi; số tiền viết bằng chữ chỉ che được dạng thường gặp. Mô hình nước ngoài chỉ nhận khi bật `ANTOVA_LLM_FOREIGN`.

## Cách tính điểm

- Mỗi NO GO là một phiếu chê cho từng loại lý do. Mỗi GO là một phiếu khen, chia đều cho lĩnh vực, địa bàn và chủ đầu tư.
- Với từng tiêu chí: `((khen + 2) / (khen + chê + 4) - 0,5) x 40`. Bỏ 1, 3, 5 gói vì cùng lý do thì trừ 4, 9, 11 điểm.
- "Giá thấp" áp cho gói bằng hoặc rẻ hơn gói đã bỏ, "giá cao" áp cho gói bằng hoặc đắt hơn.
- Tổng cộng trừ tối đa 20 điểm, cộng vào điểm mẫu hiện có. Không loại gói, không sửa khẩu vị.
- Chỉ 200 điều gần nhất và 200 gói tham gia gần nhất được tính.
- Không lưu điểm, tính lại mỗi lần đọc. Bỏ NO GO, ghi lý do khác hay xóa một điều đã hiểu thì điểm cũ hết tác dụng ngay.

## Bảng `decision_reading`, `decision_signal` (changeset 025)

`decision_reading` giữ trạng thái từng lần AI đọc. `decision_signal` giữ từng điều AI rút ra; người dùng xóa thì ghi `removed_at`, không mất dòng.

## Cách làm và vì sao

| Quyết định | Vì sao | Phương án đã bỏ |
|---|---|---|
| Chỉ thêm dòng, không sửa, không xóa | Giữ đủ mọi lần đổi ý để học về sau | Một dòng mỗi gói: gọn hơn nhưng mất lịch sử |
| NO GO chỉ ẩn gói đang chờ quyết định, không xóa | Gói ở Đã lưu vẫn có thể có file, bản nháp, kết quả chấm; bỏ NO GO là thấy lại đủ | Xóa như trước đây: mất hồ sơ mà không báo |
| Bấm lại NO GO với lý do trống hoặc y như cũ thì giữ dòng cũ | Không xóa mất lý do đồng nghiệp đã ghi, bấm đúp không gọi AI hai lần | Luôn thêm dòng mới |
| Máy chủ tự ghi GO khi gói chuyển trạng thái | Không màn nào quên ghi được | Frontend gọi thêm một API |
| Lý do để trống vẫn được | Bắt buộc thì người dùng gõ cho có, dữ liệu kém đi | Bắt buộc nhập |
| Điều AI hiểu có hiệu lực ngay, không hỏi xác nhận | Chỉ đổi thứ hạng, sai thì gói vẫn còn trong danh sách và xóa được | Bắt xác nhận từng câu: phiền hơn lỗi nó tránh |
| Nộp, trúng, trượt không vào nhật ký | Đó là kết quả, không phải ý thích của công ty | Ghi mọi lần đổi trạng thái |

## Giới hạn

- NO GO cũ trong `localStorage` không được chuyển sang, phải chọn lại. Trước đó giao diện ghi rõ là dữ liệu mẫu.
- Chưa có màn xem nhật ký, mới có API.
- Chưa đo với câu lý do của nhà thầu thật. Số đo bên dưới dùng câu tự soạn.
- "Ngại gói từ X trở xuống" theo giá hiện tại của gói đã bỏ. Gói được nhập lại với giá khác thì mốc này đổi theo.
- Hai người quyết định về cùng một gói trong cùng tích tắc thì nhật ký có thể thiếu một dòng. Gói và hồ sơ không mất.
- AI lỗi thì lý do đó chưa được đọc lại. Dòng `FAILED`, và dòng `PENDING` còn kẹt khi backend tắt giữa chừng, để dành cho lịch chạy đêm.
- Mức cộng trừ là lựa chọn ban đầu, chưa đo với người dùng thật.
- Điểm nền vẫn là điểm mẫu (M1-04).
- Gói đang dự thầu từ trước khi có bảng này chưa có dòng `GO`.

## Đo với SmartBot

Ngày 02/01/2027, 80 câu tự soạn, đáp án ghi trước khi gọi, cùng một gói thầu giả. 30 câu thuộc loại khó: nói vòng, không dấu, viết tắt, cài lệnh cho AI.

| | Đúng | Trừ điểm oan |
|---|---|---|
| 50 câu thường | 49 | 0 |
| 30 câu khó | 29 | 0 |

Hai câu sai đều không đổi điểm của gói nào: một câu tạm thời bị xếp vào thiếu năng lực, một câu thuộc loại khác bị xếp vào tạm thời. Mỗi câu mất khoảng 1 giây, lâu nhất 3 giây. Chế độ `mock` chỉ dò từ khóa nên kém hơn nhiều, đúng 24/50 câu thường ở bản đầu.

## Kiểm thử

- `backend/src/test/java/vn/antova/TenderDecisionTest.java`, chạy trên H2 qua HTTP. Xếp hạng theo lý do nằm trong `PreferenceTest`.
- `ai-service/tests/test_reasons.py`: hợp đồng với backend, câu trích bịa, che số tiền và số điện thoại.
- Đã chạy thử với PostgreSQL 17 ở máy, database trống: changeset 025 áp được. Chưa chạy trên Neon.
- Đã thử trên trình duyệt ở 1440px và 390px: chọn NO GO kèm lý do, lý do 1000 ký tự liền nhau, bỏ NO GO, chọn NO GO khi gói vừa được tham gia ở nơi khác, thứ hạng đổi sau khi ghi lý do, xóa một điều đã hiểu, và ghi NO GO khi dịch vụ AI đang tắt.
