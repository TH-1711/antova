package vn.antova;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiClient.IndexResult;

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

    /** Nạp HSMT ở test nào cũng chạy job lập chỉ mục. Test cần kết quả khác thì tự khai lại. */
    @BeforeEach
    void indexingSucceeds() {
        when(aiClient.indexDocument(any(), any(), anyList())).thenReturn(new IndexResult(0, 0));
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
