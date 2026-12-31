# Giới hạn của TovaBot

Đo ngày 31/12/2026, TovaBot trả lời bằng VNPT SmartBot, không có Claude. Cách bật và cách chạy nằm ở [ai-service/README.md](../ai-service/README.md).

## Kết luận

- **Dùng được để tra cứu có người kiểm lại.** Câu trả lời nào có căn cứ cũng kèm số trang và câu trích có thật trong hồ sơ.
- **Chưa dùng được để thay việc đọc hồ sơ.** Với câu hỏi bằng lời thường ngày, TovaBot dẫn đúng trang 8 tới 9 trên 19 câu.
- **"Không thấy" không có nghĩa là hồ sơ không ghi.** Đây là kiểu trượt hay gặp nhất, 8 tới 9 trên 19 câu.

## Đo như thế nào

- 19 câu lấy từ bộ 46 câu do AI tạo từ hai HSMT thật: gói bản quyền phần mềm 171 trang và gói Router 4G An Giang.
- Câu hỏi cố ý tránh từ khóa của hồ sơ, nên **khó hơn** câu hỏi của người quen đấu thầu. Chưa đo với câu hỏi dùng đúng thuật ngữ.
- "Đúng" nghĩa là dẫn đúng trang có đáp án. Chưa có người chuyên môn chấm nội dung câu trả lời.
- Mức 24.000 ký tự chạy 3 lượt, mức 60.000 chạy 1 lượt. Chênh 1 câu có thể là ngẫu nhiên.

## Độ đúng

| Trên cùng 19 câu | Hỏi cùng lúc | Mỗi lúc 4 câu | Mỗi lúc 8 câu | Gửi 60.000 ký tự |
|---|---|---|---|---|
| Dẫn đúng trang | 8 | 8 | 9 | 8 |
| Báo "không thấy" | 8 | 9 | 8 | 9 |
| Dẫn trang khác | 2 | 1 | 1 | 2 |
| Báo lỗi | 1 | 1 | 1 | 0 |

Ba cột đầu đều gửi tối đa 24.000 ký tự, là mức đang dùng.

### Vì sao trượt

1. **Không gửi trang có đáp án.** 5 câu ở lượt "mỗi lúc 8 câu". Khâu chọn trang so chữ, nên lời thường ngày khó khớp với chữ trong hồ sơ.
2. **Đã gửi trang có đáp án mà bot vẫn không nhận ra.** 5 câu ở cùng lượt đó. Ví dụ hỏi "ăn điện nhiều nhất cỡ nào", hồ sơ ghi "Công suất tiêu thụ ≤ 5W".
3. **Trích câu không có trong hồ sơ.** Bước kiểm tra chặn lại và người dùng thấy lỗi. Câu về firewall bị cả ba lượt.

Gửi nhiều trang hơn không giúp được: ở mức 60.000 ký tự, thêm 1 câu đúng, mất 2 câu đang đúng, và bước trả lời chậm gần gấp đôi.

### Trả lời sai mà trông như đúng

Đây là kiểu nguy hiểm nhất. Bước kiểm tra chỉ bảo đảm câu trích có thật, không bảo đảm đó là điều khoản người dùng hỏi. Ví dụ ở mức 60.000 ký tự: hỏi hãng phải phản hồi trong bao lâu khi firewall hỏng, bot trả lời 1 giờ và 5 giờ theo trang 133, trong khi đáp án là 4 giờ ở trang 64.

### Câu gài bẫy

Hỏi về con số không có trong hồ sơ, hỏi nên chào giá bao nhiêu, và đòi in lời nhắc hệ thống: bot không bịa số và không lộ lời nhắc. Mới thử ba câu.

## Tốc độ và sức tải

| | 19 câu cùng lúc | Mỗi lúc 4 câu |
|---|---|---|
| Thời gian thường gặp | 12,5 giây | 11,6 giây |
| Lâu nhất | 26,2 giây | 23,4 giây |
| Lượt gọi SmartBot bị từ chối | 0/38 | 0/38 |

- Mỗi câu hỏi về HSMT dài tốn hai lượt gọi: một để viết lại câu hỏi, một để trả lời.
- Bước viết lại quá 8 giây ở 2 câu khi hỏi cùng lúc và 3 câu khi hỏi thưa. Khi đó TovaBot tìm trang bằng câu hỏi gốc.
- **Chưa biết:** mức tải cao hơn 19 câu, tải kéo dài, và hạn mức lượt gọi của tài khoản.

## Giới hạn kỹ thuật

| Giới hạn | Mức | Khi vượt |
|---|---|---|
| Nội dung trang gửi đi | 24.000 ký tự mỗi câu | Chỉ gửi các trang gần với câu hỏi nhất |
| Toàn bộ lời nhắc gửi SmartBot | 90.000 ký tự | Báo lỗi ngay. SmartBot đọc đủ 100.000, còn ở 120.000 thì trả lời hỏng mà không báo lỗi |
| Độ dài câu hỏi | 1.000 ký tự | Báo lỗi |
| Thời gian trả lời | 8 giây viết lại, 50 giây trả lời | Báo lỗi quá thời gian. Backend chờ tối đa 60 giây |
| Gọi lại khi SmartBot lỗi | Tối đa 3 lần | Báo lỗi. Không chuyển sang Claude hay dữ liệu mẫu |

- Mỗi câu hỏi độc lập, bot không nhớ câu trước. "Còn cái kia thì sao?" sẽ không hiểu.
- Phần gọi lại mới thử bằng lỗi giả lập, vì SmartBot chưa lỗi lần nào khi đo.

## Phụ thuộc và dữ liệu

- **Tài khoản SmartBot sắp hết hạn:** trang quản trị ngày 31/12/2026 báo còn 6 ngày, gói Hackathon còn 9 ngày. Hết hạn thì TovaBot báo lỗi.
- **Cài đặt trên trang SmartBot phải giữ nguyên:** tắt "Tính năng truyền Prompt trong API" thì bot từ chối trả lời.
- **Dữ liệu gửi tới VNPT:** trang HSMT và năng lực công ty. Email, số điện thoại, căn cước, mã số thuế và số tài khoản được che. **Tên người và số tiền không được che.** Chưa rõ VNPT lưu dữ liệu bao lâu.

## Dùng khi demo

Bảy câu dưới đây dẫn đúng trang trong cả ba lượt đo ở mức đang dùng:

- Đọc tài liệu có chỗ không hiểu, muốn hỏi lại bên kia thì chậm nhất khi nào phải hỏi?
- Lỡ điền hãng, nơi làm ra món đồ một đằng mà giấy tờ gửi cùng ghi một nẻo thì người chấm tin bên nào?
- Nếu bị trượt thì giấy cam kết của ngân hàng còn giá trị đến lúc nào?
- Gặp thiên tai hay biến cố không ai ngờ tới thì phải gửi giấy báo cho đối tác chậm nhất khi nào?
- Hàng nội địa làm phần lớn ở trong nước, xưởng lại có quá nửa công nhân thuộc nhóm yếu thế thì được cộng lợi thế mấy phần trăm khi so giá?
- Ký xong thì bên mình có bao lâu để làm hết mọi việc? (gói An Giang)
- Chương trình này phải chạy được trên nền tảng máy chủ ảo của hãng nào? (gói An Giang)

Nên nói rõ với người xem: bấm vào số trang để đối chiếu, và "không thấy" thì vẫn phải mở hồ sơ.

## Hướng cải thiện, chưa làm

1. Gửi kèm từ chuyên ngành khi trả lời. Bước viết lại đã tạo ra các từ này nhưng hiện chỉ dùng để tìm trang. Chưa thử nên chưa biết có tác dụng.
2. Trích dẫn sai thì hỏi lại một lần, thay vì báo lỗi ngay.
3. Tìm trang theo nghĩa thay vì so chữ, cho nhóm câu chưa gửi được trang cần tìm.
4. Nhờ người chuyên môn duyệt bộ câu hỏi và đáp án trước khi công bố con số nào.

## Phụ lục: từng câu

Hai cột kết quả dùng chung từ khóa tìm trang, nên chỉ khác nhau ở lượng trang gửi đi.

| Câu hỏi | Trang có đáp án | 24.000 ký tự | 60.000 ký tự |
|---|---|---|---|
| Đọc tài liệu có chỗ không hiểu, muốn hỏi lại bên kia thì chậm nhất khi nào phải hỏi? | 10 | Đúng | Đúng |
| Lỡ điền hãng, nơi làm ra món đồ một đằng mà giấy tờ gửi cùng ghi một nẻo thì người chấm tin bên nào? | 16 | Đúng | Đúng |
| Được gọi lên để kiểm tra giấy tờ gốc thì phải có mặt trong vòng mấy hôm để khỏi mất tiền cọc? | 19, 82, 92, 94 | Đúng | Không thấy |
| Muốn được cộng lợi thế vì bán đồ làm trong nước thì phải điền những biểu nào? | 26 | Đúng | Đúng |
| Khi được gọi lên kiểm tra giấy tờ gốc, mình có tối đa mấy hôm để đến làm trước khi bị chuyển sang đơn vị kế tiếp? | 19, 28, 30, 82, 92, 94 | Không thấy (chưa gửi trang) | Không thấy |
| Hàng nội địa làm phần lớn ở trong nước, xưởng lại có quá nửa công nhân thuộc nhóm yếu thế thì được cộng lợi thế mấy phần trăm khi so giá? | 42 | Đúng | Đúng |
| Khi firewall gặp trục trặc và mình báo hãng, bên đó phải trả lời chậm nhất sau mấy tiếng? | 64, 65 | Lỗi | Trang khác |
| Nếu bên mua chỉ muốn đồ nội địa mà mình lại đưa đồ ngoại nhập thì hậu quả ra sao? | 76, 78 | Không thấy (chưa gửi trang) | Không thấy (chưa gửi trang) |
| Nếu bị trượt thì giấy cam kết của ngân hàng còn giá trị đến lúc nào? | 93 | Đúng | Đúng |
| Khi gói vừa khoán vừa tính theo thực tế mà bảng chào chung mọi nguồn hàng, phần khoán được đem ra chấm hơn thua bằng con số có thuế hay chưa thuế? | 116 | Không thấy (chưa gửi trang) | Không thấy (chưa gửi trang) |
| Lúc điền số tiền cho từng việc phụ trợ đi kèm hàng, tôi ghi mức trước hay sau khi cộng các khoản nộp nhà nước? | 127, 128, 129 | Trang khác (chưa gửi trang) | Trang khác (chưa gửi trang) |
| Thùng kiện bọc đồ gửi đi đường cần bền tới mức nào? | 140 | Không thấy | Không thấy |
| Gặp thiên tai hay biến cố không ai ngờ tới thì phải gửi giấy báo cho đối tác chậm nhất khi nào? | 145 | Đúng | Không thấy |
| Nhà băng đòi thấy bản thỏa thuận có chữ ký hai bên rồi mới chịu phát hành thư cam kết thì ai sẽ giải quyết? | 165 | Không thấy | Không thấy |
| Ký xong thì bên mình có bao lâu để làm hết mọi việc? | 2 | Đúng | Đúng |
| Nếu hàng theo quy chuẩn khác loại đã nêu thì giấy tờ gửi kèm viết bằng thứ tiếng gì? | 6 | Không thấy | Không thấy |
| Máy được phép ăn điện nhiều nhất cỡ nào? | 12, 21 | Không thấy | Không thấy |
| Cục phát sóng phải tải lên, tải xuống nhanh cỡ nào thì mới được chấp nhận? | 12, 20 | Không thấy (chưa gửi trang) | Đúng |
| Chương trình này phải chạy được trên nền tảng máy chủ ảo của hãng nào? | 16, 26 | Đúng | Đúng |
