# M2-25: Kịch bản kiểm thử danh sách hồ sơ và thanh 7 giai đoạn

Nguồn: spec "[FE] Danh sách hồ sơ + thanh 7 trạng thái", plan đã duyệt, `DossierStageLogic`, `BidStatus`. Hồ sơ là một gói đang dự thầu (bid).

**Chuẩn bị**

- Thử trình duyệt chỉ với database cục bộ (`npm run dev:local`), không dùng Neon chung.
- Giả lỗi hoặc làm chậm API: bọc `window.fetch` trong console, không sửa mã. Bấm chuyển trang trong app, không F5, để bản bọc còn tác dụng.
- Seed chỉ có vài gói thầu. Muốn thử phân trang phải thêm ít nhất 11 gói vào database cục bộ, hoặc giả response của `/bids`.
- Giai đoạn 2 cần đã trích yêu cầu, giai đoạn 5 cần đã chấm (cần AI service, chế độ mock) khi gói đã có trong dự thầu và chưa khóa.

## 1. Luồng đúng

| Mã | Điều kiện | Thao tác | Kết quả mong đợi | Cách kiểm |
|---|---|---|---|---|
| TC01 | Đăng nhập ADMIN, rồi STAFF | Bấm menu "Hồ sơ dự thầu" | Cả hai vai trò vào được `/dossiers`, mục menu được đánh dấu. `/bids` giữ nguyên tab, nút và 20 dòng mỗi trang | Thử trình duyệt |
| TC02 | Bid SAVED, chưa có yêu cầu | Mở `/dossiers` | Trạng thái gói "Đã lưu". "1/7 Mới phát hiện" | Thử trình duyệt; `DossierScoreTest.giaiDoanTheoViecDaLam` |
| TC03 | Bid SAVED, đã trích xong yêu cầu | Mở `/dossiers` | "2/7 Đang đánh giá" | Như TC02 |
| TC04 | Bid PREPARING, chưa chấm (có hoặc không có yêu cầu) | Mở `/dossiers` | "4/7 Đang soạn". Đoạn 3 "chưa có", không tô là đã xong | Thử trình duyệt; đọc `DossierStageLogic` |
| TC05 | Bid PREPARING, đã chấm | Mở `/dossiers` | "5/7 Đang kiểm". Đoạn 6 "chưa có" | Như TC02 |
| TC06 | Ba bid SUBMITTED, WON, LOST | Mở `/dossiers` | Cả ba "7/7 Đã khóa", trạng thái gói vẫn khác nhau. Đoạn 3 và 6 vẫn "chưa có" | Thử trình duyệt; đọc `BidStatus.locksDossier` (test sẵn có chỉ phủ SUBMITTED) |
| TC07 | Bid đã chấm, đang SUBMITTED | Ở `/bids` đưa về đang soạn, rồi về đã lưu; quay lại `/dossiers` sau mỗi bước | Lần lượt "5/7 Đang kiểm", rồi "2/7 Đang đánh giá". Không còn giai đoạn cũ | Thử trình duyệt |
| TC08 | Có vài bid | So từng cột với `/bids` | Đủ tên, mã, chủ đầu tư, hạn đóng thầu (giờ Việt Nam), trạng thái gói. Bid vừa cập nhật nằm trên. Không có tab lọc | Thử trình duyệt |
| TC09 | Có bid | Bấm "Mở hồ sơ" ở dòng thứ hai, rồi bấm quay lại của trình duyệt | Tới đúng `/tenders/{tenderId}/dossier` của gói đó (không phải bidId). Quay lại đúng trang danh sách | Thử trình duyệt |
| TC10 | Có N bid ở trang 1 | Xem network | Một `GET /api/v1/bids?status=&page=1&perPage=10` và một `/bids/{id}/stage` cho mỗi dòng (bản dev có thể thêm request bị hủy do StrictMode). Không gọi `/api/dossiers` | Thử trình duyệt; đọc code |

## 2. Biên

| Mã | Điều kiện | Thao tác | Kết quả mong đợi | Cách kiểm |
|---|---|---|---|---|
| TC11 | 10 bid, rồi 11 bid | Mở `/dossiers`, bấm "Sau", "Trước" | 10 bid: không có phân trang. 11 bid: trang 1 có 10, trang 2 có 1, URL `?page=2`, trang 1 không ghi `?page` | Thử trình duyệt |
| TC12 | Đang ở `?page=2` | F5, mở link ở tab mới, back/forward | Luôn đúng trang theo URL | Thử trình duyệt |
| TC13 | URL sai | Mở `?page=abc`, `0`, `-1`, `2.5`, `1000000000` | Không trắng trang, không kẹt ở lỗi mà "Tải lại" không gỡ được (backend trả 400 cho số lẻ hoặc trên 100000) | Thử trình duyệt; đọc code |
| TC14 | Có bid, `?page=99` | Mở URL | Báo trang không có dữ liệu, có đường về trang 1. Không hiện "chưa có hồ sơ" | Thử trình duyệt |
| TC15 | Công ty chưa có bid | Mở `/dossiers`, rồi `/dossiers?page=3` | `EmptyState` có link `/tenders`, ở cả hai URL (`total = 0`) | Thử trình duyệt |
| TC16 | Tên gói và chủ đầu tư rất dài, không có dấu cách | Xem ở 390px và 1440px | Xuống dòng, không cắt mất chữ, không cuộn ngang | Thử trình duyệt |
| TC17 | Stage phản hồi chậm | Sang trang 2 khi trang 1 còn đang tải stage | Giai đoạn không dính sang dòng khác. Dữ liệu cũ được làm mờ trong lúc tải. Request của dòng đã gỡ bị hủy | Thử trình duyệt; đọc code (key theo bidId) |

## 3. Lỗi

| Mã | Điều kiện | Thao tác | Kết quả mong đợi | Cách kiểm |
|---|---|---|---|---|
| TC18 | API `/bids` và `/stage` chậm | Mở `/dossiers` | Đầu tiên báo đang tải danh sách (`role="status"`), không nháy trạng thái trống. Sau đó dòng hiện đủ cột, riêng ô giai đoạn báo đang tải | Thử trình duyệt |
| TC19 | `/bids` trả 500 hoặc mất mạng | Mở trang, khôi phục, bấm "Tải lại" | `Alert` có lời báo và nút; bấm thì tải được. Không hiện kèm trạng thái trống | Thử trình duyệt |
| TC20 | `/stage` của đúng một bid trả 500 | Mở trang, khôi phục, bấm "Tải lại" ở dòng đó | Chỉ ô đó báo lỗi, dòng khác và link "Mở hồ sơ" vẫn dùng được. Chỉ gọi lại stage của bid đó | Thử trình duyệt |
| TC21 | Mọi `/stage` đều lỗi | Mở trang | Bảng vẫn hiện, mỗi dòng báo lỗi riêng, không vỡ bố cục | Thử trình duyệt |
| TC22 | Bid bị bỏ theo dõi ở tab khác | Bấm "Tải lại" ở dòng lỗi, rồi F5 | Dòng báo "Không tìm thấy gói đang dự thầu." (404); F5 thì dòng biến mất | Thử trình duyệt |
| TC23 | Token sai hoặc hết hiệu lực | Mở `/dossiers`; và mở khi chưa đăng nhập | 401 thì đăng xuất, về `/login`. Chưa đăng nhập cũng về `/login` | Thử trình duyệt; đọc `lib/api.ts`, `guards.tsx` |

## 4. Phân quyền theo company_id

| Mã | Điều kiện | Thao tác | Kết quả mong đợi | Cách kiểm |
|---|---|---|---|---|
| TC24 | Công ty A và B cùng theo một gói, và mỗi bên có gói riêng | Mỗi bên đăng nhập, mở `/dossiers` (đăng xuất rồi đăng nhập trong cùng tab) | Chỉ thấy bid của mình, không sót dữ liệu của phiên trước. STAFF thấy bid của công ty mình | Test sẵn có: `StaffAccessTest.staffChiThayDuLieuCongTyMinh`, `staffCuaCongTyKhacKhongLayDuocFileVaKhongSuaDuocGoiDuThau`; thử trình duyệt |
| TC25 | Người công ty B biết bidId của A | `GET /bids/{id}` và `/bids/{id}/stage` | 404 | Test sẵn có: `DossierScoreTest.congTyKhacKhongDocDuocKetQuaVaGiaiDoan` (stage), `BidFlowTest.goiDuThauDiDungTrangThai` (bid) |
| TC26 | Cùng một gói: A đã trích yêu cầu và chấm, B chưa | B xem giai đoạn | B vẫn "1/7 Mới phát hiện" | Đọc `DossierService.stage`, `ExtractionLogic.latestRequirements`, `DossierScoreLogic.isScored` (đều lọc companyId). Chưa có test riêng |
| TC27 | Mã frontend mới | Rà `screens/dossier-list/` | Không gửi companyId, chỉ gọi qua `bidApi` và `dossiersApi`. Không có token thì backend trả 401 | Đọc code; `SecurityConfig` (`anyRequest().authenticated()`). Chưa có test 401 riêng cho hai API này |

## 5. Dễ tiếp cận

| Mã | Điều kiện | Thao tác | Kết quả mong đợi | Cách kiểm |
|---|---|---|---|---|
| TC28 | 1440px và 390px, đủ các giai đoạn | Xem bảng và menu | 1440px: bảng cột, thanh 7 đoạn không vỡ. 390px: thành thẻ có nhãn, đủ 7 đoạn và chữ, không cuộn ngang. Phân biệt được đã xong, hiện tại, chưa tới, "chưa có" mà không chỉ nhờ màu | Thử trình duyệt |
| TC29 | Có phân trang và một dòng lỗi | Chỉ dùng Tab và Enter | Tới được menu, "Mở hồ sơ", "Tải lại", "Trước", "Sau" theo thứ tự đọc; focus nhìn thấy; vùng bấm cao ít nhất 44px. Thanh giai đoạn không nhận focus | Thử trình duyệt |
| TC30 | Trình đọc màn hình | Đọc cây accessibility | Một `h1`; bảng có caption; mỗi thanh đọc ra "4/7 Đang soạn" và đoạn "chưa có", không đọc 7 đoạn rỗng. Link "Mở hồ sơ" và nút "Tải lại" của từng dòng có tên gói trong tên truy cập | Thử trình duyệt (`read_page`); đọc code |
