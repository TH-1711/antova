# vnSocial: thu tin và gắn nhãn (phần của Thịnh)

Trạng thái: **chờ Thịnh duyệt, chưa sửa mã.** Căn cứ: `origin/main` tại `fcacfb9`, đọc ngày 02/01/2027.

Plan này viết cho một agent chưa biết gì về phiên làm việc trước. Mọi số đo và sự thật về API vnSocial cần dùng đều ghi ở đây.

## Đọc trước khi làm

| File | Để biết gì |
|---|---|
| `AGENTS.md` | Luật của repo, kích thước mã, lệnh |
| `docs/vnsocial/hop-dong-d2-d5.md` (trên `origin/main`) | **Hợp đồng API giữa Hiếu và Thịnh.** Plan này làm các bước T1, T2, T3 và khảo sát T5 ở mục 10 của file đó. Tên trường, giới hạn độ dài, mã lỗi lấy từ đó, không tự đặt |
| `docs/vnsocial/ke-hoach-d1-d3-viec-8.md` | Phần Hiếu làm song song. Việc 8.1 cũng sửa `ai-service/app/news`, xem mục "Đụng nhau" |
| `.agent/skills/api-design/SKILL.md`, `golden/README.md` | Bắt buộc trước khi sửa `ai-service/`. Nêu một dòng `Theo mẫu: ... Khác mẫu: ... vì ...` |
| `ai-service/app/news/`, `ai-service/app/clients/press.py`, `ai-service/tests/test_investor_news.py` | Mẫu cho T1 |
| `data-pipeline/antova_data/` và `data-pipeline/tests/` | Mẫu cho T2, T3 |

Hợp đồng và plan này lệch nhau thì **hợp đồng thắng**, dừng lại và báo.

## Vì sao

vnSocial đã gọi được bằng tài khoản Hackathon và đã có 7 chủ đề thật. Nhưng:

- Client trong `data-pipeline` chưa gửi `province` nên lượt chạy thật sẽ nhận lỗi 400, và nó dừng ở 200 bài.
- Bài lấy về chỉ ghi ra file, mất khi lượt chạy trên Vercel kết thúc.
- ai-service chỉ gắn nhãn được cho bài nó tự đọc từ RSS, chưa có lệnh gắn nhãn cho bài do backend gửi sang.

## Kết quả muốn có

1. ai-service có `POST /v1/article-labels`: nhận tối đa 10 bài, trả nhãn kèm câu trích đã được code kiểm. Có bản `mock` để Hiếu nối trước.
2. Client vnSocial trong `data-pipeline` lấy đúng và đủ bài của các chủ đề đã cài, đưa về dạng bài chung của hợp đồng, không mang tên người đăng.
3. `data-pipeline` gửi bài vào `POST /api/v1/article-imports` của backend, sau một cờ bật, vì đường này Hiếu chưa làm xong.
4. Một ghi chú ngắn: nguồn gói thầu có mã định danh chủ đầu tư hay không.

## Không làm

- Không sửa `backend/` và `frontend/`. Bảng, API nhập bài, job gắn nhãn là phần của Hiếu (H1 tới H5).
- Không đổi `POST /v1/investor-news`: giữ nguyên hành vi và bộ 6 nhãn của nó.
- Không làm T4 (danh sách tên gọi khác): chờ H2 và chờ tên chủ đầu tư thật.
- Không làm luật "nhiều bài mạng xã hội cùng nói một việc mới hiện", đếm đột biến, vector BGE-M3. Đó là giai đoạn 2.
- Không gọi hai API `hot-keywords`, `hot-posts` của vnSocial: đang lỗi 500 phía VNPT, đã quyết bỏ.
- Không tạo, sửa, xóa chủ đề trên trang vnSocial.
- Không điền `provinces` của bài. Trường này không bắt buộc, để sau.
- Không dựng lại Airflow, Spark.

## Sự thật đã đo về vnSocial (02/01/2027)

Không cần gọi thật để biết các điều này. Test dùng dữ liệu tự viết theo đúng dạng dưới đây.

**API.** Gốc: `https://api-vnsocialplus.vnpt.vn/social-api/v1`.

| Lệnh | Gửi | Nhận |
|---|---|---|
| `POST /login` | `{"username", "password"}` | `{"success": true, "object": {"token", "expiredTime", "account": {...}}}`. Token sống khoảng 8 giờ |
| `GET /projects?type=TOPIC_POLICY` | header `x-access-token` | `{"success": true, "code": 200, "object": {"total": 7, "data": [{"id", "name", "type", "status", ...}]}}` |
| `POST /projects/posts` | `project_id`, `source`, `start_time`, `end_time` (mili giây), `from`, `size`, `reactionary: false`, **`province`** | `{"success": true, "code": 200, "object": [ {bài}, ... ]}`. `object` là danh sách, không có tổng số |

- **Thiếu `province` hoặc để rỗng thì nhận HTTP 400** `{"success": false, "message": "Truyền thiếu tham số"}`. Giá trị `all` lấy toàn quốc.
- **Sai token hay sai mật khẩu vẫn trả HTTP 200** với `success: false`. Phải đọc `success`. Mã chủ đề không tồn tại thì 404.
- `size` 100 chạy được. Hết bài khi trang trả ít hơn `size`.
- `source` nhận một trong: `baochi`, `facebook`, `forum`, `youtube`, `tiktok`.
- Mỗi lệnh mất 0,1 tới 0,8 giây.

**Một bài.** Mọi giá trị đều là chuỗi, kể cả số và đúng sai.

```json
{
  "userId": "...", "userName": "...",
  "sourceId": "danviet.vn", "sourceName": "danviet.vn", "domain": "danviet.vn",
  "postLink": "https://danviet.vn/bai-1.html",
  "title": "Tiêu đề", "description": "Đoạn mở đầu", "content": "Toàn văn",
  "tags": "Cao tốc Quy Nhơn - Pleiku", "pictures": "[...]", "logoLink": "[...]",
  "senti": "positive", "type": "", "isSpam": "False",
  "createDate": "2027-01-02T13:10:00.000+07:00", "updateDate": "2027-01-02T13:20:33.624+07:00",
  "docId": "734B...", "numShares": "0", "numComments": "0", "numInteractions": "0"
}
```

- `senti` là `positive`, `neutral` hoặc `negative`. Đây là câu trả lời cho mục "chưa biết" trong hợp đồng.
- **Báo chí:** `title`, `description`, `content` đều có. `content` điển hình 4.600 ký tự, dài nhất đã thấy 65.000.
- **Mạng xã hội:** toàn bộ chữ nằm ở `title` (đã thấy dài 1.360 ký tự), `description` và `content` rỗng. `sourceName` là tên trang, nhóm **hoặc tên một cá nhân**, không phân biệt được. `domain` là `facebook.com`, `tiktok.com`, `youtube.com`, hoặc tên diễn đàn.
- `userName` và `userId` là người đăng. Không bao giờ được mang đi.

**Chủ đề đang có trên tài khoản.** Mã chủ đề (`id`) đổi mỗi khi chủ đề bị tạo lại, nên chỉ tin vào tiền tố của tên.

| Tên trên vnSocial | `topicCode` | `topicGoal` | Bài báo trong 7 ngày |
|---|---|---|---|
| A1 Dự án sắp triển khai | `A1` | `EARLY_ALERT` | 90 |
| A2 Kế hoạch lựa chọn nhà thầu | `A2` | `EARLY_ALERT` | 35 |
| A3 Mời thầu | `A3` | `EARLY_ALERT` | 110 |
| A4 Trúng thầu | `A4` | `GO_NO_GO` | 266 |
| A5 Hủy thầu, đổi lịch | `A5` | `RISK` | 86 |
| A6 Kiến nghị, vi phạm, chậm trả | `A6` | `RISK` | 221 |
| A8 Chính sách đấu thầu | `A8` | `KNOWLEDGE` | 94 |

- Gộp 7 chủ đề: 902 lượt bài báo, 732 đường dẫn khác nhau, 532 tiêu đề khác nhau. 131 bài nằm ở từ hai chủ đề trở lên. 441 lượt bài mạng xã hội.
- Khoảng một phần ba bài báo là bài đăng lại, trùng tiêu đề nhưng khác đường dẫn.
- vnSocial dò từ khóa trong cả thân bài, nên chỉ khoảng 25% tiêu đề thật sự nói về đấu thầu. Lọc bài không liên quan là việc của backend (bước 3 ở mục 5.3 của hợp đồng), không làm ở đây.

## Cách làm

| Quyết định | Vì sao | Phương án đã bỏ |
|---|---|---|
| `/v1/article-labels` có kiểu nhãn riêng gồm 8 giá trị, `/v1/investor-news` vẫn dùng kiểu 6 giá trị | Hợp đồng ghi "`/v1/investor-news` giữ nguyên". Giao diện Radar hiện chỉ biết 6 nhãn | Thêm hai nhãn vào `NewsLabel` dùng chung |
| Tách phần "gắn nhãn và kiểm câu trích" trong `news/service.py` thành hàm dùng chung cho cả hai lệnh | Một cổng kiểm, không chép mã | Viết lại cổng kiểm cho lệnh mới |
| `topicCode`, `topicGoal` suy từ tiền tố tên chủ đề, bảng ánh xạ nằm trong một file Python | `id` chủ đề đổi khi tạo lại. Thêm chủ đề chỉ sửa một bảng | Lưu `id` trong cấu hình |
| Chủ đề có tên không khớp bảng thì bỏ qua và ghi log | Tài khoản có thể có chủ đề thử | Gửi với `topicCode` rỗng |
| `sourceName` của bài mạng xã hội là tên nền tảng: "Facebook", "TikTok", "YouTube", "Diễn đàn" | `sourceName` của vnSocial có thể là tên cá nhân, hợp đồng cấm gửi tên cá nhân | Gửi `sourceName` gốc |
| Mặc định chỉ lấy `baochi`. Bốn nguồn mạng xã hội bật bằng biến môi trường | Hợp đồng ghi giai đoạn 1 chỉ `PRESS`. Thịnh muốn có mạng xã hội sớm, nên client phải sẵn | Lấy cả năm nguồn ngay |
| Một bài nằm ở nhiều chủ đề thì giữ chủ đề có mục tiêu ưu tiên cao nhất: `RISK`, rồi `GO_NO_GO`, `EARLY_ALERT`, `KNOWLEDGE` | Hợp đồng chỉ có một `topicCode` mỗi bài. Màn Radar là đích của giai đoạn 1 | Gửi bài nhiều lần |
| Gửi bài vào backend nằm sau cờ `ANTOVA_PUBLISH_ARTICLES`, mặc định tắt | `POST /api/v1/article-imports` chưa có. Bật sớm thì lịch hằng ngày báo lỗi mỗi ngày | Gửi luôn và để lỗi |
| Mỗi lượt lấy 2 ngày gần nhất | Hợp đồng đề xuất, vì Vercel dừng sau 300 giây. Backend tự bỏ bài đã có | 7 ngày như hiện nay |

## Các bước

Hai nhánh từ `origin/main`, mỗi nhánh một worktree riêng. Hai nhánh không đụng file của nhau nên chạy song song được.

| Nhánh | Bước |
|---|---|
| `feat/article-labels` | 1, 2 |
| `feat/vnsocial-thu-tin` | 3, 4, 5 |

Sau mỗi bước chạy đạt `npm run test:arch` rồi mới sang bước sau. Không commit, để thay đổi trong worktree cho Thịnh xem diff.

### Bước 1: `/v1/article-labels`, bản `mock`

Mục đích: Hiếu có một lệnh đúng hợp đồng để nối `AiClient` và job, chưa cần mô hình.

| File | Sửa gì |
|---|---|
| `ai-service/app/news/schemas.py` | Thêm `ArticleLabel` (6 nhãn cũ cộng `EARLY_LEAD`, `POLICY`), `ArticleToLabel` (`id`, `title` tối đa 500, `summary` tối đa 2000), `ArticleLabelsRequest` (1 tới 10 bài, `id` không trùng), `LabelledArticle` (`id`, `label`, `quote` cùng có hoặc cùng `None`), `ArticleLabelsResult` (`mode`, `labels`) |
| `ai-service/app/news/mock.py` | Hàm trả `OTHER` kèm câu trích là phần đầu tiêu đề cho mỗi bài. Ghi `GIẢ LẬP` và `TODO` theo cách file đang làm |
| `ai-service/app/news/article_labels.py` (mới) | `label_articles(request, llm)`. Ở bước này chỉ có nhánh `llm is None` trả bản mẫu |
| `ai-service/app/news/router.py`, `ai-service/app/main.py` | Đăng ký `POST /v1/article-labels`. Dùng `AnswererDep` như lệnh cũ |
| `ai-service/tests/test_article_labels.py` (mới) | Xem "Test" bên dưới |

Test của bước 1:

- Tập tên trường của request và response đúng như mục 6 của hợp đồng (viết kiểu bài so tên trường trong `test_investor_news.py`).
- 0 bài, 11 bài, hai bài trùng `id`, `title` quá 500: nhận 422.
- Bản mẫu trả đúng một dòng cho mỗi `id`, `mode` là `MOCK`.
- Gửi kèm trường `content` thì không xuất hiện ở đâu trong response.

### Bước 2: `/v1/article-labels`, bản `api`

Mục đích: mô hình gắn một trong 8 nhãn, code kiểm câu trích, giữ nguyên lệnh cũ.

| File | Sửa gì |
|---|---|
| `ai-service/app/news/service.py` | Tách phần gọi mô hình và kiểm câu trích trong `_label` thành hàm dùng chung nhận danh sách trang và lời dặn. `find_news` gọi hàm đó, kết quả không đổi |
| `ai-service/app/news/article_labels.py` | Lời dặn mới: 6 nhãn cũ chép nguyên văn, thêm `EARLY_LEAD` (chủ trương đầu tư, bố trí vốn, kế hoạch lựa chọn nhà thầu, dự án sắp có gói thầu) và `POLICY` (luật, nghị định, thông tư, hướng dẫn về đấu thầu). Nối số trang mô hình thấy với `id` của bài |
| `ai-service/app/core/labels.py` | Thêm mục đích gửi cho lệnh mới nếu cách ghi nhận của file này cần |
| `ai-service/README.md` | Một mục cho lệnh mới, theo kiểu mục "Tin về chủ đầu tư cho Radar" |
| `ai-service/tests/test_article_labels.py` | Thêm các ca bên dưới |

Luật phải giữ:

- Chỉ tiêu đề và tóm tắt đi tới mô hình.
- Mô hình trả câu trích không có trong đúng bài đó: `label` và `quote` của bài là `null`. Dùng lại `Evidence` và cách bỏ dấu ngoặc tròn của lệnh cũ.
- Mô hình trả số trang lạ hoặc trả hai dòng cho một trang: bỏ dòng thừa, không lỗi.
- Response luôn đủ mọi `id` đã gửi, đúng thứ tự gửi, không có `id` lạ.
- Mô hình lỗi hoặc trả sai mẫu: 502 kèm `detail` tiếng Việt tối đa 300 ký tự. Xem `app/errors.py` và cách lệnh cũ báo lỗi.

Test của bước 2, dùng mô hình giả `FakeLlm` và fixture `use_llm` trong `tests/conftest.py` như `test_investor_news.py`. Mục đích gửi dùng lại `Purpose.LABEL_NEWS` nếu hợp:

- Nhãn `EARLY_LEAD` và `POLICY` đi qua được.
- Câu trích sai bài: cả hai trường `null`.
- Mô hình trả thiếu một bài: bài đó `null`, các bài khác vẫn có nhãn.
- Mô hình ném lỗi: 502.
- `test_investor_news.py` chạy đạt mà không sửa ca nào.

### Bước 3: client vnSocial lấy đúng và đủ

Mục đích: một hàm trả danh sách bài đúng dạng mục 5.3 của hợp đồng, không có tên người đăng.

| File | Sửa gì |
|---|---|
| `data-pipeline/antova_data/topics.py` (mới) | Bảng tiền tố tên chủ đề sang `topicCode` và `topicGoal`, đúng bảng 7 chủ đề ở trên. Hàm đọc tiền tố từ tên |
| `data-pipeline/antova_data/config.py` | `vnsocial_province` (mặc định `all`), `vnsocial_sources` (mặc định `("baochi",)`), `vnsocial_days` (mặc định 2). Đọc từ `ANTOVA_VNPT_VNSOCIAL_PROVINCE`, `ANTOVA_VNPT_VNSOCIAL_SOURCES`, `ANTOVA_VNPT_VNSOCIAL_DAYS` |
| `data-pipeline/antova_data/sources/vnsocial.py` | Gửi `province`. `size` 100, lặp tới khi trang thiếu, có trần số trang mỗi chủ đề mỗi nguồn và ghi log khi chạm trần. Lấy từng nguồn trong `vnsocial_sources`. Bỏ chủ đề không có trong bảng. Đổi bài sang dạng hợp đồng |
| `data-pipeline/antova_data/jobs/mentions.py` | Làm sạch đường dẫn theo loại nguồn. Bỏ trùng trong một lượt: theo đường dẫn, và bài `PRESS` theo tiêu đề đã chuẩn hóa. Giữ bài có mục tiêu ưu tiên cao nhất |
| `.env.example`, `data-pipeline/README.md` | Ba biến mới, bỏ câu "chỉ lấy nguồn báo chí" nếu không còn đúng |
| `data-pipeline/tests/test_sources.py`, `test_jobs.py` | Xem "Test" bên dưới. Sửa máy chủ giả trả `object` là danh sách như API thật |

Đổi một bài vnSocial sang dạng hợp đồng:

| Trường gửi đi | Lấy từ |
|---|---|
| `url` | `postLink` đã làm sạch. Báo chí: bỏ phần sau `?` và `#`. Mạng xã hội: chỉ bỏ `utm_*` và `fbclid` |
| `title` | Báo chí: `title`. Mạng xã hội: 500 ký tự đầu của `title` |
| `summary` | Báo chí: `description`, cắt còn 2000. Mạng xã hội: `title` cắt còn 2000. Không có thì `""` |
| `content` | Chỉ báo chí, cắt còn 20.000 |
| `publishedAt` | `createDate`, đã có múi giờ |
| `sourceType` | `baochi` là `PRESS`, bốn nguồn còn lại là `SOCIAL` |
| `sourceName` | Báo chí: `domain`. Mạng xã hội: tên nền tảng |
| `sentiment` | `positive`, `neutral`, `negative` thành chữ hoa. Giá trị khác thành `None` |
| `topicCode`, `topicGoal` | Từ tên chủ đề |

Bỏ bài có `isSpam` là `"True"`, bài thiếu `postLink` hoặc thiếu `title`.

Test của bước 3, dữ liệu tự viết, **không chép bài thật hay tên người thật vào repo**:

- Mọi lệnh `POST /projects/posts` đều có `province`.
- 250 bài giả: gọi ba trang, nhận đủ 250.
- Chạm trần số trang: dừng và không lỗi.
- `userName`, `userId` và `sourceName` của bài mạng xã hội không xuất hiện trong kết quả.
- Hai video `youtube.com/watch?v=a` và `?v=b` cho hai đường dẫn khác nhau. `?utm_source=x&fbclid=y` bị bỏ.
- `senti` lạ cho `sentiment` là `None`.
- Chủ đề tên "Thử" bị bỏ qua, chủ đề `status` là `false` bị bỏ qua.
- Một bài ở cả A4 và A6: còn một bài, `topicCode` là `A6`.
- Hai bài báo cùng tiêu đề khác đường dẫn: còn một bài.
- Ca `success: false` với HTTP 200 đang có vẫn đạt.

### Bước 4: gửi bài vào backend, sau cờ

Mục đích: khi Hiếu xong `POST /api/v1/article-imports` thì chỉ cần bật một biến.

| File | Sửa gì |
|---|---|
| `data-pipeline/antova_data/config.py` | `publish_articles`, đọc từ `ANTOVA_PUBLISH_ARTICLES`, mặc định tắt |
| `data-pipeline/antova_data/publish.py` | `publish_articles`: lô 50 bài, header `X-Import-Key`, cộng bốn số `created`, `updated`, `duplicates`, `unmatched` |
| `data-pipeline/antova_data/sources/press.py` hoặc `jobs/mentions.py` | Bài RSS về cùng dạng: `sourceType` là `PRESS`, `sourceName` là "Báo Đấu thầu", `sentiment` là `None`, không có `topicCode` |
| `data-pipeline/antova_data/run.py` | Cờ bật: sau bước đẩy gói thầu thì gửi bài, không ghi file và không gọi `link_tenders`. Cờ tắt: giữ đúng hành vi hiện nay |
| `.env.example`, `data-pipeline/README.md` | Biến mới và thứ tự "gói thầu trước, bài sau" |
| `data-pipeline/tests/test_sources.py`, `test_run.py` | Xem bên dưới |

Test của bước 4:

- 120 bài: ba lệnh với 50, 50, 20 bài, đều có khóa. Bốn số được cộng đúng.
- Cờ tắt: không có lệnh nào tới `/article-imports`, kết quả như trước.
- Cờ bật mà backend trả 404: bước đó vào danh sách lỗi, các bước khác vẫn chạy.
- Gói thầu được gửi trước bài.
- Không có trường nào ngoài danh sách ở mục 5.3 của hợp đồng trong dữ liệu gửi đi.

### Bước 5: khảo sát mã định danh chủ đầu tư (chỉ đọc)

Mục đích: trả lời câu "chưa biết" đầu tiên ở mục 12 của hợp đồng.

- Đọc `data/raw` (60 gói thật) và `data-pipeline/antova_data/sources/apify.py`: nguồn có trường nào là mã định danh của bên mời thầu không, có `detailUrl` hoặc `source_url` không.
- Không sửa mã. Ghi kết quả trong báo cáo cuối: tên trường, ví dụ một giá trị, có ở bao nhiêu trên 60 gói.

## Đụng nhau với việc của Hiếu

Việc 8.1 của Hiếu thêm bốn trường vào `NewsItem` trong `ai-service/app/news/schemas.py`, `service.py`, `mock.py`. Bước 1 và 2 cũng sửa ba file này.

- Trước khi bắt đầu, chạy `git fetch` và xem `origin/main` đã có bốn trường `source_type`, `source_name`, `sentiment`, `verified` chưa. Có rồi thì tách nhánh từ đó.
- Chưa có thì cứ làm, chỉ **thêm** vào ba file, không sắp xếp lại phần đang có, để lúc gộp ít xung đột.
- Không tự thêm bốn trường đó. Đó là việc của Hiếu.

## Xong khi

| Trường hợp | Kết quả |
|---|---|
| Gọi `/v1/article-labels` ở chế độ `mock` với 3 bài | 3 dòng, `mode` là `MOCK`, đúng tên trường của hợp đồng |
| Câu trích không có trong bài | `label` và `quote` là `null` |
| `/v1/investor-news` | Mọi test cũ đạt, không sửa ca nào |
| Hai video YouTube khác nhau | Hai đường dẫn khác nhau |
| Bài mạng xã hội có tên người đăng | Tên không xuất hiện trong dữ liệu gửi đi |
| Client vnSocial | Mọi lệnh lấy bài có `province` |
| `ANTOVA_PUBLISH_ARTICLES` tắt | Lượt chạy hằng ngày giống hệt hiện nay |
| `npm run test:arch` | Đạt ở cả hai nhánh |
| `npm test` | Đạt phần `ai` và `scripts`. Phần khác hỏng vì lý do có sẵn thì ghi rõ |
| Test của `data-pipeline` | Đạt. Chạy bằng `npm run data:test` (cần Docker) hoặc `pytest` trong môi trường có `requirements-dev.txt` |

Chưa kiểm được trong plan này, phải ghi rõ trong báo cáo:

- Gọi vnSocial thật bằng client mới. Tài khoản nằm trên máy của Thịnh, agent không đọc.
- Gửi bài vào backend thật. Chờ H3.
- Chất lượng nhãn của SmartBot với hai nhãn mới. Chưa có bộ bài gắn nhãn tay.

## Ràng buộc

- Repo công khai: không đưa khóa, tên tài khoản, mã chủ đề thật, bài thật hay tên người thật vào mã, test, log.
- Không in, không đọc `~/Downloads/env` và các file `.env`.
- Kích thước mã theo `AGENTS.md`: file nên dưới 200 dòng, trần 400. Hàm nên dưới 40 dòng, trần 80. `test_sources.py` vượt thì tách phần vnSocial ra file riêng.
- ArchUnit hoặc ESLint báo lỗi thì sửa mã, không nới luật.
- Chú thích và docstring theo ngôn ngữ của file đang sửa: `ai-service` viết tiếng Anh, `data-pipeline` viết tiếng Việt.
- Máy này: Maven không có trong PATH, bản có sẵn ở `~/.m2/wrapper/dists/apache-maven-3.9.13-bin/*/apache-maven-3.9.13/bin`, thêm vào PATH thì `npm run test:arch` chạy được. Worktree mới không có `ai-service/.venv` và `frontend/node_modules`: chạy `npm run setup` hoặc mượn bằng symlink từ checkout chính. macOS không có lệnh `timeout`.
- Lỗi hạ tầng (mất mạng, hết hạn mức) thì dừng và báo, không tự thử lại nhiều lần.

## Báo cáo cuối

Trả lời trong tin nhắn cuối, không viết file báo cáo. Gồm: file đã sửa ở từng nhánh, lệnh test đã chạy kèm kết quả, phần chưa kiểm được, kết quả bước 5, và dòng trạng thái:

```text
Status: DONE | DONE_WITH_CONCERNS | BLOCKED | NEEDS_CONTEXT
Summary: một hai câu
Concerns/Blockers: nếu có
```

## Cần Thịnh chốt trước khi giao

| # | Câu hỏi | Mặc định plan đang dùng |
|---|---|---|
| 1 | Nhận hợp đồng của Hiếu như đang viết: bài lưu ở bảng nghiệp vụ, bỏ D6 và D7? | Có. Plan viết theo hợp đồng |
| 2 | Mạng xã hội vào giai đoạn 1 hay chờ giai đoạn 2? | Client làm đủ năm nguồn, mặc định chỉ bật báo chí |
| 3 | Giữ hay bỏ chủ đề A1? | Giữ trong bảng ánh xạ. Bỏ trên vnSocial thì không cần sửa mã |
| 4 | Một agent làm lần lượt hay hai agent cho hai nhánh? | Hai nhánh độc lập, chạy song song được |
