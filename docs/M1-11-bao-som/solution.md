# M1-11: Báo sớm trước khi mời thầu

Sequence diagram: [sequence.md](sequence.md).

## Bài toán

Bảng WBS: "[BE] Báo sớm: khớp kế hoạch LCNT với khẩu vị, kèm việc cần chuẩn bị từ gói lĩnh vực", tiêu chí HT1, TT1. Kế hoạch lựa chọn nhà thầu (LCNT) được đăng trước thông báo mời thầu, nên công ty biết sớm gói sắp mời và việc cần chuẩn bị.

Lúc làm task chưa có hai đầu vào: dữ liệu kế hoạch LCNT thật và gói lĩnh vực (M3-07). Minh duyệt ngày 01/01/2027: làm bảng tối thiểu với **dữ liệu mẫu**, response ghi rõ `sample`.

## Endpoint

`GET /api/v1/early-alerts?page=1&perPage=20`. Bảng WBS ghi `/api/early-alerts`, thêm `v1` theo quy ước repo.

Cần token. Công ty lấy từ token, `companyId` do client gửi bị bỏ qua. ADMIN và STAFF thấy như nhau. `page` từ 1 tới 100000, `perPage` từ 1 tới 100, sai thì trả 400.

```json
{"data": [{"id": "…", "planCode": "KH-MAU-001", "name": "…", "investor": "…", "category": "Phần mềm",
  "province": "Hà Nội", "estimatedPrice": 1500000000, "expectedMonth": "2027-02-01",
  "sourceUrl": null, "sample": true,
  "preparations": [{"task": "…", "sample": true}]}],
 "meta": {"page": 1, "perPage": 20, "total": 1, "totalPages": 1}}
```

Một kế hoạch hiện ra khi đủ ba điều kiện:

1. Khớp khẩu vị theo luật lọc cứng của M1-03. Khẩu vị chưa khai thì mọi kế hoạch đều khớp.
2. `expected_month` từ tháng hiện tại trở đi, tính theo giờ Việt Nam.
3. Chưa gắn với thông báo mời thầu (`tender_id` trống). Đã mời thầu thì HSMT thật thắng.

Sắp theo tháng dự kiến, rồi mã kế hoạch.

## Bảng

| Changeset | Nội dung |
|---|---|
| 018 | `procurement_plan`: kế hoạch LCNT, dùng chung nên không có `company_id`. `field_pack_item`: việc cần chuẩn bị theo lĩnh vực |
| 019 (`context:demo`) | 6 kế hoạch mẫu, 11 việc mẫu cho 4 lĩnh vực |

Context `prod` không chạy 019, nên trên prod danh sách rỗng cho tới khi nạp dữ liệu thật.

## Cách làm và vì sao

| Quyết định | Vì sao | Phương án đã bỏ |
|---|---|---|
| Dùng lại `TasteFilterLogic.criteria` và `TenderRepo.ACCEPTED` | Gói và kế hoạch luôn lọc cùng một luật | Viết luật lọc lần thứ ba |
| Tính lúc đọc, không lưu cảnh báo theo công ty | Đổi khẩu vị là có kết quả ngay | Lưu bảng cảnh báo: chỉ cần khi gửi thông báo |
| Cờ `sample` trên từng dòng | Dữ liệu thật và mẫu nằm chung được mà vẫn phân biệt | Gắn nhãn cả response |
| Không có API ghi kế hoạch | Dữ liệu dùng chung, công ty nào cũng ghi được thì sai | `POST /api/v1/procurement-plans` |
| Không dùng Apify | Phiên cào dữ liệu báo actor gửi token reCAPTCHA rỗng cho cổng (theo trang actor, chưa tự kiểm) | Chạy actor cộng đồng |

## Nạp dữ liệu thật sau này

Thêm changeset mới chèn vào `procurement_plan` với `sample = false` và `source_url`, hoặc một job ETL. `category` và `province` phải viết đúng như bảng `tender` và `frontend/src/lib/provinces.ts`, vì luật lọc so đúng từng chữ. Khi gói được mời thầu thì điền `tender_id`.

## Cách kiểm thử

- `backend/src/test/java/vn/antova/EarlyAlert*Test.java`, chạy trên H2 qua HTTP: luồng đúng, mốc giá, ranh giới tháng, phân trang, 400, 401, cách ly giữa công ty, ràng buộc bảng.
- `npm run test:arch` đạt. `npm test`: backend đạt, phần FastAPI dừng ở `ai-service/tests/scenarios/test_crash_whole_team.py` vì Windows không có `signal.SIGKILL` (lỗi có sẵn). Bỏ `tests/scenarios` thì 516 đạt, 21 bỏ qua.

## Chưa làm và chưa kiểm

- Migration và truy vấn mới chỉ chạy trên H2, **chưa chạy trên PostgreSQL**.
- Chưa có dữ liệu kế hoạch LCNT thật, chưa có gói lĩnh vực được chuyên gia duyệt. Việc mẫu chỉ là gợi ý chung.
- Tháng của kế hoạch mẫu cố định trong 2027, sang 2028 danh sách demo rỗng.
- Múi giờ Việt Nam chỉ kiểm bằng đọc code, chưa có test giữ được vì không tiêm `Clock`.
- Gửi thông báo (DEP-10), màn `/bao-som` (M1-13), phiên bản gói lĩnh vực (M3-07) chưa làm.
