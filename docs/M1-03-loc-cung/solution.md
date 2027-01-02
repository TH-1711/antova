# M1-03: Lọc cứng theo khẩu vị và danh sách gói

Sequence diagram: [sequence.md](sequence.md).

## Bài toán

Bảng WBS: "[BE] API lọc cứng theo khẩu vị (lưu lý do loại) và danh sách gói", tiêu chí HT1. Màn khẩu vị, danh sách gói và chi tiết gói (M1-06, M1-08) trước đó lọc và lưu ngay trên trình duyệt. Task này chuyển khẩu vị, lọc cứng và lý do loại lên máy chủ.

## Endpoint

Mọi endpoint cần token. Công ty lấy từ token, `companyId` do client gửi bị bỏ qua. ADMIN và STAFF đều đọc và sửa được khẩu vị.

| Endpoint | Trả về |
|---|---|
| `GET /api/v1/profile` | Khẩu vị: `categories`, `provinces`, `minPrice`, `maxPrice`. Chưa khai thì rỗng |
| `PUT /api/v1/profile` | Lưu khẩu vị và thay lý do loại đã lưu |
| `GET /api/v1/tenders` | Chỉ gói qua được lọc. Giữ `q`, `category`, `page`, `perPage` |
| `GET /api/v1/tenders/rejected` | Gói bị loại, mỗi gói kèm `reasons: [{code, message}]` |
| `GET /api/v1/tenders/{id}/match` | Lý do loại của một gói, rỗng là hợp |

`/tenders/{id}/match` không có trong bảng, thêm cho trang chi tiết gói.

Kiểm tra đầu vào: tối đa 20 lĩnh vực và 64 địa bàn, giá là số nguyên từ 0 tới 15 chữ số, giá thấp nhất không lớn hơn giá cao nhất. Sai thì trả `400 validation_error` theo từng ô, khẩu vị cũ giữ nguyên.

## Luật lọc

| Mã | Khi nào | Câu trả cho người dùng |
|---|---|---|
| `CATEGORY` | Lĩnh vực không nằm trong danh sách đã chọn | Lĩnh vực X chưa được chọn |
| `PROVINCE` | Địa bàn không nằm trong danh sách đã chọn | Địa bàn X chưa được chọn |
| `PRICE_LOW` | Giá dưới mức thấp nhất | Giá gói thấp hơn mức ... |
| `PRICE_HIGH` | Giá trên mức cao nhất | Giá gói cao hơn mức ... |

Tiêu chí bỏ trống là không giới hạn. Giá đúng bằng mốc thì không loại. Một gói có thể có nhiều lý do, theo thứ tự trên.

## Bảng (changeset 017)

| Bảng | Giữ gì |
|---|---|
| `taste_profile` | Một dòng mỗi công ty. Danh sách lưu dạng chuỗi nối bằng xuống dòng |
| `tender_rejection` | Lý do loại theo công ty, gói và mã, ghi lại mỗi lần lưu khẩu vị |

## Cách làm và vì sao

| Quyết định | Vì sao | Phương án đã bỏ |
|---|---|---|
| Danh sách tính trực tiếp từ khẩu vị, không đọc `tender_rejection` | Gói nạp sau lần lưu khẩu vị vẫn được lọc đúng | Đọc từ bảng: gói mới sẽ lọt vào nhóm phù hợp |
| Vẫn ghi `tender_rejection` mỗi lần lưu | Đúng yêu cầu "lưu lý do loại" | Chỉ tính khi đọc, không lưu |
| `/api/v1/profile` ở `forecast`, dữ liệu ở `company` | Lưu khẩu vị phải tính lại lý do loại, hai module không được gọi vòng | Sự kiện từ `company` sang `forecast` |
| Khóa dòng `company` khi lưu | Hai người cùng lưu thì chạy lần lượt, không trộn lý do của hai khẩu vị | Dựa vào `saveAndFlush`: không chắc có khóa |
| Luật viết bằng Java | `evaluate` trong `ai-service` chỉ so số và chưa có endpoint | Gọi `ai-service` |

Luật lọc được viết ở hai nơi: `TenderRepo.ACCEPTED` để phân trang trong database, `TasteFilterLogic.reasons` để sinh lý do. Sửa một nơi thì sửa cả nơi kia. Test `haiNhomKhongGiaoNhauCongLaiDuNamGoiVaKhopVoiMatch` bắt được lệch.

## Frontend

Chỉ sửa `lib/matching.ts` (giữ chữ ký, các màn gọi không đổi), `MatchNotice.tsx` và `TasteProfileScreen.tsx`. Khẩu vị cũ lưu trên trình duyệt không được chuyển sang, phải khai lại.

## Cách kiểm thử

- `backend/src/test/java/vn/antova/Taste*Test.java`, chạy trên H2 qua HTTP.
- `npm run test:arch` và `npm test`. Trên Windows, phần FastAPI của `npm test` dừng ở `ai-service/tests/scenarios/test_crash_whole_team.py` vì không có `signal.SIGKILL`. Lỗi này có từ commit `9edf059`, không thuộc task này.
- Đã thử trên trình duyệt với backend H2: lưu khẩu vị (cả trường hợp sai giá), hai nhóm gói, trang chi tiết, NO GO.

## Chưa làm và chưa kiểm

- Nhãn "Dữ liệu mẫu" ở khung "So với khẩu vị" (`MatchPanel.tsx`) còn giữ nguyên, dù chỉ điểm là mẫu.

- Điểm và xếp hạng vẫn là điểm mẫu (M1-04). NO GO đã lên máy chủ ở [M1-06](../M1-06-nhat-ky-go-no-go/solution.md).
- Vì còn điểm mẫu và NO GO ghép ở trình duyệt, frontend còn tải hết mọi trang của cả hai nhóm rồi mới cắt trang.
- Frontend gọi ba request riêng. Có người lưu khẩu vị đúng lúc đang tải thì một gói có thể tạm nằm sai nhóm, tải lại là hết.
- Lưu khẩu vị nạp mọi gói bị loại và ghi từng dòng. Khi có hàng nghìn gói cần chia lô.
- Không lọc theo hạn đóng thầu.
- Địa bàn so đúng từng chữ, nên bước nạp gói (M1-02) phải ghi tên tỉnh theo danh sách trong `frontend/src/lib/provinces.ts`.
- Migration 017, truy vấn mới và khóa dòng mới chạy trên H2, chưa chạy trên Postgres.
- Không có test giữ khóa khi lưu đồng thời: bài test tái hiện mất khoảng 45 giây mỗi lần chạy nên không đưa vào repo.
