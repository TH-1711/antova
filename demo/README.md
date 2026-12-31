# Demo phần AI

Một trang chạy trên máy, gọi thẳng mã trong `ai-service/`, dùng gói Router 4G của Điện lực An Giang (`IB2600642489`) và giấy tờ mẫu trong `seed/`. Không cần database, backend hay frontend. Năng lực công ty trong demo là dữ liệu giả.

## Chạy

Cài một lần, trong `ai-service` (đã chạy `npm run setup` thì bỏ qua):

```
python3.12 -m venv .venv
.venv/bin/pip install -r requirements-dev.txt
```

Rồi chạy `demo/chay.sh` và mở http://127.0.0.1:18200.

Câu trả lời của SmartBot cho kịch bản bên dưới đã nhớ sẵn trong `nho/`, nên xem được khi không có khóa. Code kiểm và code chấm vẫn chạy thật. Trên trang có ghi câu nào là phát lại.

Muốn AI trả lời mới thì điền bốn biến `ANTOVA_VNPT_SMARTBOT_*` trong `.env` ở thư mục gốc, rồi bật "Gọi AI mới". Khi đó nội dung HSMT và giấy tờ được gửi sang VNPT, nên chỉ dùng HSMT công khai và dữ liệu giả.

## Kịch bản

1. **Đọc HSMT.** AI trích yêu cầu kèm số trang và câu trích, code chặn câu trích không có thật.
2. **Chấm hồ sơ.** Bảo lãnh 100 ngày, HSMT đòi 120 ngày: không đạt. Sửa rồi chấm lại.
3. **Giao đội agent.** Tải lại trang trước bước này để giấy tờ về như ban đầu, rồi trả lời các câu hỏi bằng "Điền lời mẫu". Đã sửa bản cam kết tiến độ ở bước 2 thì đội không còn chỗ lệch để họp.
4. **Họp đội.** Pháp chế ghi 60 ngày, Kỹ thuật ghi 55 ngày. Mỗi bên đưa bằng chứng, người dùng chốt, agent sửa bản nháp của mình.

## Bộ đo tìm chỗ lệch

`bo-do/` có 50 ca từ ba gói thầu công khai: 36 ca cài lỗi, 14 ca sạch. Cần khóa SmartBot.

| Lệnh | Việc |
|---|---|
| `bo-do/chay.sh` | Chấm cách họp đội, khoảng 1 phút |
| `bo-do/chay.sh --cach mot-ai` | Chấm cách một AI đọc cả bốn phần, để so |
| `bo-do/chay.sh --kiem` | Chỉ kiểm bộ ca, không gọi AI |

Kết quả ngày 31/12/2026, SmartBot, mỗi ca 3 lượt:

| | Họp đội | Một AI |
|---|---|---|
| Tìm được lỗi đã cài | 28/36 | 28/36 |
| Ca sạch không bị báo nhầm | 13/14 | 14/14 |
| Số lần gọi AI | 518 | 150 |

Hai cách tìm lỗi ngang nhau trên bản nháp ngắn. Họp đội có thêm phần đưa bằng chứng và tự sửa, bộ đo này chưa chấm phần đó.

Một nhóm ca được giữ kín, lệnh chỉ in số ca sai của nhóm này. Đừng chỉnh luật theo các ca đó.

## Còn thiếu

- 12 mục số trong `hop_doi.py` viết cho gói Router. Gói khác có số nằm ngoài danh mục thì chỉ còn AI soát.
- "0,115 tỷ đồng" bị đọc sai thành 115 tỷ (ca C41).
- Chưa thử với hồ sơ dài. Họp đội chưa nằm trong AI core.
