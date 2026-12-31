package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.antova.common.ai.AiClient;
import vn.antova.common.persistence.AiMode;
import vn.antova.common.security.AiAccess;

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

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AiClient aiClient;

    /** Chạy như đồng hồ thật. Test cần giờ khác thì đặt lại clock.instant(), hết test tự trở về giờ thật. */
    @MockitoSpyBean
    Clock clock;

    @Autowired
    AiAccess aiAccess;

    /** Như lúc chạy mock: mọi công ty gọi được AI. Test cần chế độ khác thì tự đặt lại. */
    @BeforeEach
    void aiDangOCheDoMock() {
        aiAccess.remember(AiMode.MOCK);
    }

    String waitForStatus(String location, String token) throws Exception {
        for (int i = 0; i < 100; i++) {
            var body = mvc.perform(get(location).header("Authorization", token)).andReturn()
                    .getResponse().getContentAsString();
            String status = JsonPath.read(body, "$.data.status");
            if (!status.equals("PENDING")) {
                return status;
            }
            Thread.sleep(50);
        }
        return "PENDING";
    }

    /** Mỗi tài khoản đăng ký từ một địa chỉ riêng, như người dùng khác nhau, nên không chạm mức đăng ký mỗi giờ. */
    String register(String email) throws Exception {
        var body = mvc.perform(json("/api/v1/auth/register", registration(email)).remoteAddress(newAddress()))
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

    static String newAddress() {
        return "test-" + UUID.randomUUID();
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
