package vn.antova;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiClient.IndexResult;
import vn.antova.common.ai.AiClient.ReasonResult;
import vn.antova.common.persistence.AiMode;

/**
 * Cấu hình chung của mọi test cần Spring. Các lớp con không khai thêm bean giả hay cấu hình riêng,
 * nhờ vậy Spring dùng lại một ngữ cảnh và ứng dụng chỉ khởi động một lần.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiTestSupport {

    static final UUID TENDER_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    static final String TENDER = "/api/v1/tenders/" + TENDER_ID;

    static final Duration WAIT_CEILING = Duration.ofSeconds(30);

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AiClient aiClient;

    /** Nạp HSMT ở test nào cũng chạy job lập chỉ mục. Test cần kết quả khác thì tự khai lại. */
    @BeforeEach
    void indexingSucceeds() {
        when(aiClient.indexDocument(any(), any(), anyList())).thenReturn(new IndexResult(0, 0));
    }

    /** NO GO có lý do ở test nào cũng chạy job đọc lý do. Mặc định AI không hiểu được điều gì. */
    @BeforeEach
    void readingFindsNothing() {
        when(aiClient.readReason(anyString(), any())).thenReturn(new ReasonResult(AiMode.MOCK, List.of()));
    }

    String waitForStatus(String location, String token) throws Exception {
        return waitUntilSettled(location, "$.data.status", token);
    }

    /**
     * Nạp HSMT rồi chờ job lập chỉ mục và job trích yêu cầu chạy xong, để không test nào khai mock hay kết
     * thúc khi job còn gọi aiClient. content viết theo cú pháp chuỗi JSON. Trả về response của lệnh nạp.
     */
    ResultActions saveDocument(String token, String content) throws Exception {
        var saved = putDocument(token, content);
        waitForIndex(token);
        waitUntilSettled(TENDER + "/extractions", "$.data[0].status", token);
        return saved;
    }

    /** Chỉ nạp, không chờ. Dùng khi test cố ý giữ job đang chạy. */
    ResultActions putDocument(String token, String content) throws Exception {
        var body = "{\"content\":\"" + content + "\"}";
        return mvc.perform(json(put(TENDER + "/document"), body).header("Authorization", token))
                .andExpect(status().isOk());
    }

    String waitForIndex(String token) throws Exception {
        return waitUntilSettled(TENDER + "/document", "$.data.indexStatus", token);
    }

    private String waitUntilSettled(String url, String path, String token) throws Exception {
        var deadline = System.nanoTime() + WAIT_CEILING.toNanos();
        while (System.nanoTime() < deadline) {
            var body = mvc.perform(get(url).header("Authorization", token)).andReturn()
                    .getResponse().getContentAsString();
            String state = JsonPath.read(body, path);
            if (!state.equals("PENDING")) {
                return state;
            }
            Thread.sleep(50);
        }
        throw new AssertionError(url + " vẫn PENDING sau " + WAIT_CEILING.toSeconds() + " giây");
    }

    String register(String email) throws Exception {
        var body = mvc.perform(json("/api/v1/auth/register", registration(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.data.token");
    }

    static MockHttpServletRequestBuilder json(String url, String body) {
        return json(post(url), body);
    }

    static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    static String newEmail() {
        return "u" + UUID.randomUUID() + "@example.com";
    }

    static String registration(String email) {
        return """
                {"fullName":"Đức","email":"%s","password":"matkhau123","companyName":"Minh An Tech"}
                """.formatted(email);
    }
}
