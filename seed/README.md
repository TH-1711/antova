# Dữ liệu mẫu M2-01 (bản tạm)

- `hsmt/`: trích Bảng dữ liệu (Chương II) của 2 gói thật trên muasamcong (`.txt`, trang ngăn bằng ký tự form feed, nạp thẳng vào app được; số trang theo bản in trên web), kèm PDF Quyết định phê duyệt, Chương III và Chương V của cả 2 gói, Chương VII của IB2600642489.
- `nang_luc/`: hồ sơ GIẢ của một công ty không có thật.
- `dap_an.json`: đáp án tạm theo mẫu EXTRACT và SCORE. **Chưa được người soát** (reviewed: false).
- `do_luong/`: dữ liệu cho bộ đo bộ chấm, chạy bằng `npm run do`.

Còn thiếu: Chương VII của IB2600634363. Chương III, V, VII chưa được đưa vào `.txt` hay `dap_an.json`; chưa có yêu cầu về doanh thu, hợp đồng tương tự.

## `do_luong/`

**Toàn bộ hồ sơ trong `mau/` và `bien_the/` là DỮ LIỆU GIẢ** (công ty, ngân hàng, chứng chỉ không có thật). Đáp án biến thể **chưa được người soát**.

| File | Là gì |
|---|---|
| `mau/HS00x.json` | 2 bộ hồ sơ chép từ `nang_luc/`, đáp án lấy từ `dap_an.json` (12 ca) |
| `bien_the/BTxx.json` | Mỗi file một bộ hồ sơ, `cases` là các ca chấm trên bộ đó |
| `yeu_cau_bo_sung.json` | Yêu cầu lấy từ Chương III và V (L01-L06) |
| `trich_hsmt.json` | Đoạn chữ chép tay từ các trang PDF chứa câu trích của L01-L06, để test đối chiếu |

Sáu nhóm biến thể: `sat_nguong`, `sai_don_vi`, `thieu`, `mau_thuan`, `nham_doi_tuong`, `bay_llm`.

Một bộ hồ sơ: `tender_id`, `bidder_name`, `documents[]` (`id`, `type`, `pages[]`; tùy chọn `tender_id`, `bidder_name`, `expires_on`), `facts[]` (`field`, `value`, `unit`, `evidence` gồm `document`, `page`, `quote`). `value` và `unit` ghi như giấy tờ viết, không quy đổi. Câu trích phải có nguyên văn trong trang được trỏ tới.
