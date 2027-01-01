# Backend Spring Boot

Đọc [SKILL.md](../SKILL.md) trước: ranh giới hai dịch vụ, luồng gọi AI và quy ước REST nằm ở đó.

Dự án dùng Spring Boot 4, Java 21. Ví dụ trên mạng phần lớn viết cho bản 3, xem mục "Khác bản 3" trước khi chép.

## Module và lớp

Mỗi thư mục trong `vn/antova/` là một module, trừ `common`. `common` chứa hạ tầng và không biết module nào.

| Lớp | Việc | Được gọi | `@Transactional` |
|---|---|---|---|
| `controller` | Nhận request, kiểm tra đầu vào, trả DTO | service cùng module, `AiClient` khi phải chờ kết quả | Không |
| `service` | Điều phối một use case, đổi entity thành DTO | logic cùng module, service module khác | Có, là nơi mở transaction |
| `logic` | Quy tắc nghiệp vụ, tính toán | repo cùng module | `propagation = MANDATORY` |
| `repo` | Truy vấn | database | `propagation = MANDATORY` |
| `job` | Gọi FastAPI khi chạy nền | `AiClient`, service cùng module | Không |
| `entity`, `dto` | Dữ liệu | | |

- Service không chứa quy tắc nghiệp vụ. Có câu `if` về nghiệp vụ thì chuyển xuống logic.
- Module khác chỉ được thấy `service` và `dto`. Entity không ra khỏi module.
- Hai module cần nhau hai chiều thì một chiều dùng sự kiện, vì gọi vòng tròn bị chặn.
- Tiêm phụ thuộc qua constructor, trường `private final`. Không `@Autowired` trên trường, trừ trong test.
- DTO là `record`. Không thêm Lombok hay MapStruct.

## Transaction

- Service chỉ đọc thì dùng `@Transactional(readOnly = true)`.
- Gọi hàm khác trong cùng một class không đi qua proxy, nên `@Transactional` hay `@Async` trên hàm được gọi không có tác dụng.
- Không gọi HTTP, đọc file lớn hay chờ trong transaction, vì sẽ giữ kết nối database.
- Phát sự kiện trong service. Việc cần chạy sau commit thì nghe bằng `@TransactionalEventListener`.

## Repo và JPA

- Repo kế thừa `BaseRepo`, không dùng `JpaRepository`. Hàm có sẵn của `JpaRepository` tự mở transaction nên làm mất tác dụng của `MANDATORY`. Cần hàm chung mới thì khai báo trong `BaseRepo`.
- Repo con phải tự ghi lại `@Transactional(propagation = Propagation.MANDATORY)`, không thừa hưởng từ `BaseRepo`.
- Entity giữ ID của bảng khác bằng cột `UUID`, như `Extraction.tenderId`. Không khai `@ManyToOne` hay `@OneToMany`.
- Entity không có setter chung. Đổi trạng thái qua hàm có tên, như `finish(...)`.
- Enum lưu bằng `@Enumerated(EnumType.STRING)`.
- **Không truy vấn trong vòng lặp.** Danh sách cần dữ liệu con thì lấy một lần bằng `...IdIn(ids)` rồi gom theo ID.
- Danh sách phải có giới hạn: `Pageable` hoặc `findTop20...`. Thứ tự phải cố định, thêm `id` làm khóa phụ như `TenderRepo`.
- Tham số luôn truyền bằng `:ten`, không nối chuỗi vào câu truy vấn. Tìm bằng `like` thì thoát `%` và `_`, xem `TenderLogic.likePattern`.

## Chống trùng

Kiểm tra rồi mới ghi vẫn hở khi hai request tới cùng lúc. Dữ liệu không được trùng thì phải có ràng buộc `unique` trong database. Bước kiểm tra ở logic chỉ để báo lỗi dễ hiểu, như `email_taken`. Cần báo rõ cả khi hai request tới cùng lúc thì dùng `saveAndFlush` và bắt lỗi ngay trong logic, như `ExtractionLogic.start`.

`ApiExceptionHandler` đã đổi lỗi vi phạm ràng buộc thành `409`.

## Đầu vào và lỗi

- Body: `@Valid @RequestBody` với record có annotation kiểm tra. Mỗi annotation có `message` tiếng Việt nói cách sửa.
- Tham số trên URL: đặt `@Size`, `@Min`, `@Max` thẳng vào tham số, như `TenderController`.
- Giới hạn độ dài khớp với độ dài cột.
- Lỗi nghiệp vụ ném `ApiException` từ logic. Không bắt lỗi trong controller, `ApiExceptionHandler` đã lo.
- Không trả `e.getMessage()` của lỗi lạ ra ngoài. Ghi log kèm lỗi gốc, chỉ ghi ở một chỗ.

## Job và AiClient

- Hàm `public` của job phải có `@Async`. Bắt lỗi quanh toàn bộ thân hàm và đưa về `FAILED`.
- `AiClient` có giới hạn thời gian chờ 60 giây. Việc lâu hơn thì chia nhỏ, đừng chỉ tăng số này.
- Không tự gọi lại khi lỗi, vì mỗi lần gọi AI đều tốn tiền. Người dùng bấm chạy lại.
- Kết quả tới muộn hay tới hai lần không được ghi đè bản đã xong, như `ExtractionLogic.complete`.
- Kết quả AI là đầu vào chưa tin được. Logic kiểm tra lại trước khi lưu.
- Lần chạy AI gắn với một gói dự thầu thì kế thừa `BidRun`, `BidRunLogic`, `BidRunRepo` trong `common/persistence`. Ở đó đã có chống chạy trùng, bỏ lần đã chết, lọc theo công ty. Mẫu: module `riskradar`.
- `AiClient` ném `AiException` với lời báo đã viết cho người dùng, job đưa lời đó vào `fail`. Lỗi khác thì đưa `null` và chỉ ghi log, như `RiskScanJob`.
- Lưu `mode` của kết quả bằng enum `AiMode`, trả ra DTO tên `aiMode`.

## Database

- Đổi bảng bằng file mới trong `resources/db/changes/`, số thứ tự tăng dần. Không sửa changeset đã commit.
- `ddl-auto` là `validate`: entity lệch với bảng thì app không khởi động. Sửa entity phải kèm migration.
- SQL phải chạy được trên cả PostgreSQL và H2. Phần riêng của PostgreSQL ghi `dbms:postgresql`.
- Dữ liệu mẫu ghi `context:demo`.
- Khóa ngoại và cột hay lọc phải có index. Index nhiều cột xếp theo đúng thứ tự lọc rồi sắp xếp, như `extraction_by_company_tender`.
- Thêm cột bắt buộc vào bảng đã có dữ liệu: thêm cột cho phép trống, điền dữ liệu, rồi mới đặt `not null`.
- Thời gian dùng `Instant` và `timestamp with time zone`. Tiền dùng `numeric(18, 0)`.
- Backend chạy theo UTC, đặt trong `AntovaApplication`. Đổi sang giờ Việt Nam ở frontend.

## Test

- Logic thuần: JUnit, không bật Spring.
- Cần Spring: thêm vào lớp test cùng chủ đề, hoặc tạo lớp mới kế thừa `ApiTestSupport`. Không tự ghi `@SpringBootTest`, không khai thêm bean giả hay cấu hình riêng ở lớp con, vì Spring sẽ khởi động thêm một lần nữa, mất nhiều giây.
- Endpoint có dữ liệu riêng phải có test công ty khác nhận `404`.
- Luồng AI: dùng `AiClient` giả có sẵn trong `ApiTestSupport`, test cả kết quả đúng và kết quả thiếu căn cứ.
- Test dùng H2 nên không thấy lỗi riêng của PostgreSQL. Đổi migration hay kết nối thì chạy `npm run dev` một lần.

## Khác bản 3

| Bản 3 | Dự án này |
|---|---|
| `spring-boot-starter-web` | `spring-boot-starter-webmvc` |
| `spring-boot-starter-test` | `spring-boot-starter-webmvc-test` |
| `spring-boot-starter-oauth2-resource-server` | `spring-boot-starter-security-oauth2-resource-server` |
| `@MockBean` | `@MockitoBean` |
| `...boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc` | `...boot.webmvc.test.autoconfigure.AutoConfigureMockMvc` |
| `RestTemplate` | `RestClient`, chỉ trong `AiClient` |

Thư viện do Spring Boot quản lý thì không ghi phiên bản trong `pom.xml`. Không nâng Spring Boot, Java hay thư viện kèm trong việc khác. Thêm thư viện thì hỏi người dùng trước.
