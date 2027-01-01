# REL-02: dễ dùng, nút "Dùng dữ liệu mẫu"

## Bài toán và spec

Spec: "[FE] Dễ dùng: nút 'Dùng dữ liệu mẫu', hướng dẫn, trạng thái chờ / lỗi / rỗng".
Đầu ra: người lạ đăng ký xong tự đi trọn luồng mà không cần chuẩn bị file.

Theo mẫu: screen `tender-list` (screen ghép phần, mỗi phần một file kèm hook), `lib/` gọi API, `useQuery`, các component `Panel`, `Alert`, `Button`, `Tag`, và `mock.py` của ai-service.
Khác mẫu: trạng thái lần chạy nằm trong `lib/sampleRunStore.ts` thay cho `useAction`, vì lần chạy phải sống qua việc rời trang; phần điều phối (`lib/sampleRun.ts`) tách khỏi phần nối API (`lib/sample.ts`) để Node test được.

## Cách làm

Sơ đồ ở [sequence.md](sequence.md), hợp đồng và testcase ở [testcases.md](testcases.md).

- Trang "Thông tin thầu" có khối "Lần đầu dùng ANTOVA?" (`SampleGuide.tsx`, `useSampleRun.ts`), ghi rõ là dữ liệu giả.
- Nút chạy chuỗi trên gói demo `IB2500123582`: tìm gói, nạp HSMT, thêm chỉ số mẫu (ADMIN), trích yêu cầu, tham gia gói, tải 4 file. Xong thì mở màn xác nhận yêu cầu. Không tự xác nhận yêu cầu nào.
- Bước nào cũng xem đã có chưa rồi mới ghi. Lỗi nói tên bước, bấm lại thì làm tiếp.
- Không ghi đè HSMT hay file cùng tên. Hồ sơ đã khóa, hoặc chỉ có file riêng của công ty, thì không tải file mẫu.
- Gói đang `SAVED` được chuyển `PREPARING` như nút GO. Trạng thái khác giữ nguyên.
- Chỉ số mẫu: `contract.similar_value` = 720.000.000 VND, tên bắt đầu bằng `[Mẫu]`, chỉ thêm khi công ty chưa có chỉ số nào, kèm một PDF giả làm minh chứng rồi xác nhận.
- Mỗi người dùng một lần chạy. Rời trang rồi quay lại vẫn thấy đang chạy, và không bị tự chuyển màn. Đổi phiên giữa chừng thì không gọi thêm API.
- Bộ hồ sơ: 5 file giả trong `frontend/src/assets/sample/`, nạp bằng `?raw`.
- Mock AI: yêu cầu hợp đồng tương tự có ngưỡng `similar_contract_value >= 900.000.000 VND`. Yêu cầu bảo lãnh không có ngưỡng. Chấm bộ mẫu ra 1 "Không đạt" và 1 "Chưa rõ".
- Trạng thái chờ / lỗi: `BidAction` có chữ đang tải; khối mẫu báo bước đang làm; tải `/bids` hoặc danh sách file lỗi thì hiện `Alert` kèm "Tải lại".
- Chuyển sang `lib/` để dùng chung: `pagedText.ts` (từ `tender-detail`), `useMounted.ts` (từ `requirement-review`).

## Phương án đã bỏ

| Phương án | Vì sao bỏ |
|---|---|
| Nạp sẵn dữ liệu mẫu bằng changeset | HSMT, chỉ số, hồ sơ là dữ liệu riêng của từng công ty. Changeset cũng ngoài phạm vi task |
| Dùng file `.txt` làm minh chứng | Kho năng lực chỉ nhận PDF, JPG, PNG. Thay bằng PDF nhỏ dựng trong mã |
| Gọi trích yêu cầu ngay sau khi lưu HSMT | Máy chủ đã tự trích khi `PUT document`, gọi nữa là thừa |
| Chuyển trạng thái ngay trong `createBid`, lỗi thì xóa bid | Thêm một thao tác xóa. Thay bằng `joinBid`: lần sau thấy `SAVED` thì chuyển tiếp |
| Giữ trạng thái chạy trong component | Rời trang rồi quay lại bấm tiếp sẽ chạy hai chuỗi song song |

## Endpoint dùng

Không thêm endpoint, không đổi schema. Tiền tố `/api/v1`.

| Endpoint | Để làm gì |
|---|---|
| `GET /tenders?q=` | Tìm gói mẫu, lọc theo khẩu vị |
| `GET`, `PUT /tenders/{id}/document` | Xem đã nạp chưa, nạp HSMT |
| `GET`, `POST /tenders/{id}/extractions` | Xem lần trích, trích lại khi chưa có lần nào xong hoặc đang chạy |
| `GET`, `POST /capabilities/files` | Minh chứng mẫu |
| `GET`, `POST /capabilities/facts`, `POST /capabilities/facts/{id}/confirmation` | Chỉ số mẫu |
| `GET`, `POST /tenders/{id}/bids`, `PATCH /bids/{id}` | Tham gia gói |
| `GET`, `POST /bids/{id}/files` | File hồ sơ |
| `GET /bids` | Quyết định có hiện khối hướng dẫn không |

## Bảng ghi vào

| Bảng | Nội dung |
|---|---|
| `tender_document` | HSMT mẫu |
| `extraction`, `requirement` | Kết quả trích, do job của máy chủ ghi |
| `capability_file`, `capability`, `capability_evidence` | Minh chứng và chỉ số mẫu (ADMIN) |
| `bid`, `bid_file` | Gói tham gia và 4 file |

## Phân quyền

- Mọi bảng trên có `company_id`, lấy từ token. Gói thầu demo dùng chung, dữ liệu gắn vào gói thì riêng từng công ty (`SampleIsolationTest`).
- ADMIN: đủ chuỗi. STAFF: bỏ bước chỉ số, không gọi `/capabilities/**` (máy chủ trả 403 nếu gọi), nên kết quả chấm thiếu chỉ số mẫu nếu công ty chưa có.

## Cách kiểm thử

```
cd frontend && node --test "tests/**/*.test.mjs"      # không nằm trong npm test, phải chạy riêng
mvn -o -f backend/pom.xml test -Dtest='Sample*Test'   # JAVA_HOME trỏ JDK 21, dùng H2
cd ai-service && .venv/Scripts/python -m pytest -q tests/test_sample_mock.py tests/test_api.py
npm run test:arch
```

Thử tay không cần Docker và không đụng database thật, mỗi lệnh một cửa sổ. Không đặt biến `SPRING_DATASOURCE_*`. Cổng 8000, 8085, 9005 phải trống.

```
cd ai-service && ANTOVA_AI_MODE=mock .venv/Scripts/python -m uvicorn app.main:app --port 8000
mvn -o -f backend/pom.xml spring-boot:test-run -Dspring-boot.run.profiles=test   # H2 trong bộ nhớ, context demo
cd frontend && npm run dev                                                       # http://127.0.0.1:9005
```

Lượt thử lúc code chạy cùng cách này nhưng ở cổng 18000, 18085, 19005; bộ lệnh cổng mặc định ở trên chưa chạy đúng nguyên văn.

## Chưa làm, chưa kiểm được

- Chưa thử tay: STAFF, AI tắt, hồ sơ khóa, lỗi tải danh sách file, đổi tài khoản giữa chừng, dùng bằng bàn phím.
- Gói demo đóng thầu 08/02/2027. Chưa thử luồng mẫu sau mốc đó.
- Gói demo chỉ có khi Liquibase chạy context `demo`. Cấu hình mặc định là `prod`; chưa kiểm trên Neon hay prod.
- Chế độ `api` (gọi Claude thật) chưa thử. Con số 1 "Không đạt", 1 "Chưa rõ" chỉ đúng với mock.
- Radar Rủi Ro chưa nằm trong luồng mẫu (M3-04).
- Quay lại trang giữa chừng: khi chạy xong, khối vẫn hiện tới lần tải trang sau. Bấm lại không ghi trùng.
