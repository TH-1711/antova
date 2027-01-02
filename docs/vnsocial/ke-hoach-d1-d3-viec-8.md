# Kế hoạch D1, D3 và việc 8

Trạng thái: **kế hoạch, chưa sửa mã**. Căn cứ: mã trên `main` tại `3b0fc3f` ngày 02/01/2027 và file [vnsocial-cho-po.docx](../vnsocial-cho-po.docx). Người làm: Hiếu. Phần D2, D5 nằm ở [hop-dong-d2-d5.md](hop-dong-d2-d5.md).

## Tóm tắt

| Việc | Kết quả người dùng thấy | File mã | File test | Chờ ai |
|---|---|---|---|---|
| D1 | Không thấy gì. Một gói không bị nhân đôi vì `ib26...` và `IB26...` | 1 | 1 | Không |
| D3 | Trang chi tiết gói có link mở gói gốc trên muasamcong | 13 | 3 | Không |
| Việc 8 | Thẻ tin có tên nguồn, sắc thái, dòng "Chưa kiểm chứng" | 8 | 3 | Không. Báo Thịnh vì có sửa `ai-service/app/news` |

Tất cả chỉ **thêm**: không đổi tên, không đổi kiểu, không bỏ trường nào đang có.

Thứ tự: D1, D3, rồi việc 8. Việc 8 dùng lại hàm kiểm link ở bước D3.2.

## Tên trường

Đây là tên đề xuất. Muốn đổi thì đổi ở bảng này trước khi viết mã, vì [hop-dong-d2-d5.md](hop-dong-d2-d5.md) dùng lại đúng các tên này.

| Trường | Kiểu | Có ở | Ý nghĩa |
|---|---|---|---|
| `sourceUrl` | chuỗi, tối đa 1000, trống được | Gói thầu | Link gói gốc. Trùng tên với `sourceUrl` của Cảnh báo sớm |
| `sourceType` | `PRESS`, `SOCIAL` | Tin | Báo chí hay mạng xã hội |
| `sourceName` | chuỗi, tối đa 200 | Tin | Tên để hiện, ví dụ "Báo Đấu thầu". Không bao giờ là tên cá nhân |
| `sentiment` | `POSITIVE`, `NEUTRAL`, `NEGATIVE`, hoặc `null` | Tin | Sắc thái do vnSocial chấm. Báo Đấu thầu không có nên là `null` |
| `verified` | `true`, `false` | Tin | `false` thì giao diện ghi "Chưa kiểm chứng" |

Tách `verified` khỏi `sourceType` vì tin mạng xã hội có thể được báo chí xác nhận sau.

---

## D1. Chuẩn hóa mã gói khi nhập

Theo mẫu: `TenderImportLogic` đang có. Khác mẫu: không.

**Sửa** `forecast/logic/TenderImportLogic.java`: khóa của `latest` là mã đã cắt khoảng trắng hai đầu và viết hoa bằng `toUpperCase(Locale.ROOT)`. Phần còn lại giữ nguyên, vì tra gói cũ và tạo gói mới đều dùng khóa này.

**Không làm:** từ chối mã không đúng dạng `IB` kèm 10 số, khác với file gốc.

- Kiểm ở request thì một mã sai làm hỏng cả lô, tối đa 200 gói.
- Chưa biết thông báo sửa đổi có thêm đuôi phiên bản không. Chặn lúc này có thể loại nhầm gói vừa sửa đổi.
- Test `acceptsFieldsAtTheColumnLimits` đang dùng mã 30 ký tự.

**Test** thêm vào `TenderImportTest`:

| Trường hợp | Kết quả |
|---|---|
| Nhập `IB2600999011`, rồi nhập ` ib2600999011 ` | Lần hai `created` 0, `updated` 1, vẫn một gói |
| Một lô có cả `ib2600999012` và `IB2600999012` | `created` 1, giữ bản sau |

**Trước khi nạp vào database chung:** chạy `select code from tender where code <> upper(code)`. Có dòng nào thì phải sửa dòng đó trước, nếu không lần nhập sau sẽ tạo gói thứ hai.

---

## D3. Link gói gốc trên muasamcong

`data/raw` có `source_url` cho cả 60 gói, đều là `https://muasamcong.mof.gov.vn/`, dài nhất 526 ký tự. `scripts/tenders/clean.mjs` đang bỏ trường này.

### D3.1 Backend và lệnh nạp

Theo mẫu: cột `source_url` của `procurement_plan`. Khác mẫu: giữ link cũ khi lần nhập sau không có link, vì nguồn Apify chưa chắc trả link.

| File | Sửa |
|---|---|
| `db/changes/033-tender-source-url.sql` (mới) | `alter table tender add column source_url varchar(1000);` Không cần index |
| `forecast/entity/Tender.java` | Thêm cột, getter và hàm `linkTo(String url)`: `url` trống thì không đổi gì. Giữ nguyên `describe(...)` |
| `forecast/dto/TenderImportRequest.java` | `sourceUrl`: `@Size(max = 1000)` và `@Pattern` chỉ nhận `https://muasamcong.mof.gov.vn/...`. Không gửi cũng được |
| `forecast/logic/TenderImportLogic.java` | Gọi `tender.linkTo(item.sourceUrl())` sau `describe` |
| `forecast/dto/TenderResponse.java`, `forecast/service/TenderService.java` | Thêm `sourceUrl` ở cuối. Không thêm vào danh sách gói |
| `scripts/tenders/clean.mjs` | Lấy `source_url`. Không đúng tên miền hoặc quá 1000 ký tự thì gửi `null`, không loại gói |

Backend vẫn kiểm link dù lệnh nạp đã lọc, vì link này sẽ nằm trong `href`. Bên gửi phải đưa link lạ về `null`, nếu không cả lô bị trả 400.

`TenderResponse` cũng được gửi nguyên khối sang ai-service trong `BidContext` và `AgentRunStart`. Đã xem `app/shared.py`: kiểu `Tender` ở đó chỉ nhận `code`, `name`, `investor`, `category` và bỏ qua trường lạ, nên link không tới mô hình.

**Test**

- `TenderImportTest`: nhập có link rồi đọc chi tiết thấy link; nhập lại không có link thì link cũ còn; link tên miền khác hoặc `http` nhận 400; không gửi `sourceUrl` vẫn 200.
- `clean.test.mjs`: bài "đúng 7 trường" thành 8 trường. Mẫu đang dùng `https://example.com/goi`, nên kết quả là `null`. Thêm một ca link thật.

### D3.2 Chuyển link dùng chung ra khỏi màn Cảnh báo sớm

Không đổi hành vi, chỉ chuyển chỗ. `ExternalSource` đang nằm trong `screens/tender-list/`. Trang chi tiết gói cũng cần, nên theo luật số 5 phải đưa vào `components/`.

| File | Sửa |
|---|---|
| `lib/sourceLink.ts` (mới) | `sourceLinkOf` chuyển từ `earlyAlertParams.ts`. Không import gì, để `node --test` nạp thẳng được |
| `components/ExternalSource.tsx` (mới) | Chuyển từ `earlyAlertColumns.tsx`. Dòng ẩn cho trình đọc màn hình nhận từ ngoài: "của kế hoạch ..." hoặc "của gói thầu ..." |
| `screens/tender-list/earlyAlertColumns.tsx`, `earlyAlertParams.ts` | Dùng bản chung |
| `frontend/tests/earlyAlertParams.test.mjs` | Đổi chỗ import của `sourceLinkOf`, giữ nguyên mọi ca |

`test:arch` cảnh báo khi component chung chưa có trong `golden/frontend.md`. Thêm một dòng vào đó là sửa golden ref, **phải được duyệt trước**.

### D3.3 Hiện link ở trang chi tiết

| File | Sửa |
|---|---|
| `lib/api.ts` | `sourceUrl?: string \| null` trong `Tender`, ghi chú "chỉ có ở chi tiết gói" |
| `screens/tender-detail/TenderFacts.tsx` | Dùng `ExternalSource`. Không có link thì không hiện gì |

**Xong khi**

- [ ] Nạp 60 gói bằng `npm run seed:tenders -- --local`, mở một gói thấy link và bấm ra đúng gói
- [ ] 5 gói demo không có link thì không có nút, không có khoảng trống
- [ ] Xem ở 390px và 1440px

**Chưa gồm:**

- Cụm dữ liệu gửi `detailUrl` của Apify (`data-pipeline/antova_data/jobs/tenders.py`, một dòng). Lượt chạy thử của Thịnh không có trường này, nên để Thịnh thêm khi nguồn có.
- Nạp lại trên Neon. Việc này đổi bảng và ghi database chung, phải được đồng ý riêng.
- Lưu mã kế hoạch `PL`. Mã nằm sẵn trong link (`planNo`) của cả 60 gói, tách ra được khi làm D4.

---

## Việc 8. Tên nguồn, sắc thái, chưa kiểm chứng

Làm được ngay với nguồn Báo Đấu thầu đang có. Khi có vnSocial chỉ đổi giá trị, không đổi hợp đồng.

### 8.1 ai-service và backend

Theo mẫu: `NewsItem` đang có. Khác mẫu: không.

`POST /v1/investor-news` và `POST /api/v1/bids/{bidId}/investor-news`, mỗi phần tử của `items` có thêm bốn trường:

```json
{
  "title": "Hủy thầu gói cáp số 3",
  "url": "https://baodauthau.vn/a.html",
  "publishedAt": "2026-12-31T15:18:13Z",
  "mention": "INVESTOR",
  "label": "CANCELLED",
  "quote": "vừa hủy gói cáp số 3",
  "sourceType": "PRESS",
  "sourceName": "Báo Đấu thầu",
  "sentiment": null,
  "verified": true
}
```

| File | Sửa |
|---|---|
| `ai-service/app/news/schemas.py` | Bốn trường trong `NewsItem`. `source_type`, `source_name`, `verified` bắt buộc có, `sentiment` mặc định `None` |
| `ai-service/app/news/service.py`, `mock.py` | Điền `PRESS`, "Báo Đấu thầu", `None`, `True` |
| `common/ai/AiClient.java` | Bốn trường ở cuối record `NewsItem`. `verified` là `Boolean`, không phải `boolean`, để bản ai-service cũ thiếu trường vẫn đọc được |
| `riskradar/dto/InvestorNewsResponse.java`, `controller/InvestorNewsController.java` | Chuyển bốn trường ra |

**Test**

- `test_investor_news.py`: bài so đúng tập tên trường phải thêm bốn tên.
- `InvestorNewsTest`, `AiClientTest`: đọc và trả đủ bốn trường; phản hồi cũ thiếu bốn trường vẫn đọc được.

### 8.2 Giao diện

File gốc giao phần này cho Minh. Hợp đồng ở 8.1 là đủ để Minh làm.

| File | Sửa |
|---|---|
| `lib/news.ts` | Bốn trường, cho phép thiếu. Bỏ ghi chú "Luôn là bài trên baodauthau.vn" |
| `screens/risk-radar/NewsList.tsx` | Thay chữ "Báo Đấu thầu" viết cứng bằng `sourceName`. `sentiment` là `null` thì không hiện. `verified` là `false` thì hiện nhãn "Chưa kiểm chứng". Link đi qua `sourceLinkOf` ở D3.2 |

Trước khi bật vnSocial, link phải đi qua `sourceLinkOf`: hiện ai-service chỉ nhận bài từ `baodauthau.vn`, sau đó link sẽ tới từ nhiều trang.

---

## Cách chạy

Tách nhánh mới từ `main`. Mỗi bước chạy đạt `npm run test:arch` rồi mới sang bước sau.

| Bước | Số file, tính cả test |
|---|---|
| D1 | 2 |
| D3.1a migration, entity, request, logic, test | 5 |
| D3.1b response, service, lệnh nạp, test | 4 |
| D3.2 | 5, thêm golden ref nếu được duyệt |
| D3.3 | 2 |
| 8.1a ai-service | 4 |
| 8.1b backend | 5 |
| 8.2 | 2, Minh làm |

Trước khi báo xong: `npm test`, `npm run build`, và chạy `npm run dev` một lần với PostgreSQL vì có migration mới.

## Cần bạn chốt

1. Bốn tên trường của tin: giữ như bảng trên hay đổi?
2. Có duyệt thêm `ExternalSource` vào `golden/frontend.md` không?
3. Nạp lại 60 gói lên Neon lúc nào? Chưa nạp lại thì gói trên bản chung chưa có link.
