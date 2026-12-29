package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;
import vn.antova.aihub.entity.Extraction;
import vn.antova.aihub.entity.ExtractionStatus;
import vn.antova.aihub.logic.ExtractionLogic;
import vn.antova.aihub.repo.ExtractionRepo;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.company.entity.Company;
import vn.antova.company.repo.CompanyRepo;

/** Gom mọi test cần Spring vào một lớp để chỉ khởi động ứng dụng một lần. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiTest {

    private static final UUID TENDER_ID = UUID.fromString("00000000-0000-4000-8000-000000000001");
    private static final String TENDER = "/api/v1/tenders/" + TENDER_ID;

    @Autowired
    MockMvc mvc;

    @Autowired
    CompanyRepo companyRepo;

    @Autowired
    ExtractionLogic extractionLogic;

    @Autowired
    ExtractionRepo extractionRepo;

    @Autowired
    TransactionTemplate tx;

    @MockitoBean
    AiClient aiClient;

    @Test
    void dangKyRoiDangNhap() throws Exception {
        var email = newEmail();
        register(email);

        mvc.perform(json("/api/v1/auth/login", login(email.toUpperCase(), "matkhau123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.token").isNotEmpty())
                .andExpect(jsonPath("$.data.user.companyName").value("Minh An Tech"))
                .andExpect(jsonPath("$.data.user.passwordHash").doesNotExist());
        mvc.perform(json("/api/v1/auth/login", login(email, "saimatkhau")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("bad_credentials"));
        mvc.perform(json("/api/v1/auth/login", login(newEmail(), "matkhau123")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("bad_credentials"));
        mvc.perform(json("/api/v1/auth/register", registration(email)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("email_taken"));
    }

    @Test
    void dangKyThieuThongTinThiBaoTungO() throws Exception {
        mvc.perform(json("/api/v1/auth/register", "{\"email\":\"sai\",\"password\":\"ngan\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.details.length()").value(4));
    }

    @Test
    void thieuHoacSaiTokenThiBiChan() throws Exception {
        mvc.perform(get("/api/v1/tenders")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
        mvc.perform(get("/api/v1/tenders").header("Authorization", "Bearer abc.def.ghi"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void timGoiThau() throws Exception {
        var token = register(newEmail());
        mvc.perform(get("/api/v1/tenders").param("q", "BẢN QUYỀN").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].code").value("IB2500123456"));
        mvc.perform(get("/api/v1/tenders").param("q", "%").header("Authorization", token))
                .andExpect(jsonPath("$.meta.total").value(0));
        mvc.perform(get("/api/v1/tenders").param("perPage", "9999").header("Authorization", token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void trichYeuCauChiCongTyMinhXemDuoc() throws Exception {
        when(aiClient.extractRequirements(anyString())).thenReturn(List.of(
                new ExtractedRequirement("Hợp đồng tương tự", ">= 900.000.000 VND", 51, "Có quy mô tối thiểu", "Gây loại")));
        var owner = register(newEmail());
        var stranger = register(newEmail());

        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", owner))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");

        assertThat(waitForStatus(location, owner)).isEqualTo("DONE");
        mvc.perform(get(location).header("Authorization", owner))
                .andExpect(jsonPath("$.data.requirements[0].page").value(51));
        mvc.perform(get(TENDER + "/extractions").header("Authorization", owner))
                .andExpect(jsonPath("$.data[0].requirements[0].page").value(51));
        mvc.perform(get(location).header("Authorization", stranger)).andExpect(status().isNotFound());
        mvc.perform(get(TENDER + "/extractions").header("Authorization", stranger))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void aiTraThieuTrichDanThiBaoLoi() throws Exception {
        when(aiClient.extractRequirements(anyString())).thenReturn(List.of(
                new ExtractedRequirement("Hợp đồng tương tự", ">= 900.000.000 VND", 51, " ", "Gây loại")));
        var token = register(newEmail());
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("FAILED");
    }

    @Test
    void haiRequestCungLucChiMotLanTrichDuocTao() {
        var company = newCompany();
        tx.execute(s -> extractionLogic.start(company, TENDER_ID));
        assertThatThrownBy(() -> tx.execute(s -> extractionLogic.start(company, TENDER_ID)))
                .hasMessageContaining("AI đang đọc HSMT");
    }

    @Test
    void lanTrichBiTreoThiDuocChayLai() {
        var company = newCompany();
        var sixMinutesAgo = Instant.now().minus(Duration.ofMinutes(6));
        var stale = tx.execute(s -> extractionRepo.save(new Extraction(company, TENDER_ID, sixMinutesAgo)));
        tx.execute(s -> extractionLogic.start(company, TENDER_ID));
        assertThat(tx.execute(s -> extractionLogic.get(company, stale.getId())).getStatus())
                .isEqualTo(ExtractionStatus.FAILED);
    }

    @Test
    void goiRepoNgoaiTransactionThiLoi() {
        assertThatThrownBy(() -> companyRepo.save(new Company("Gọi tắt")))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private String waitForStatus(String location, String token) throws Exception {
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

    private String register(String email) throws Exception {
        var body = mvc.perform(json("/api/v1/auth/register", registration(email)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "Bearer " + JsonPath.read(body, "$.data.token");
    }

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder json(
            String url, String body) {
        return post(url).contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private UUID newCompany() {
        return tx.execute(s -> companyRepo.save(new Company("Minh An Tech"))).getId();
    }

    private static String newEmail() {
        return "u" + UUID.randomUUID() + "@example.com";
    }

    private static String registration(String email) {
        return """
                {"fullName":"Đức","email":"%s","password":"matkhau123","companyName":"Minh An Tech"}
                """.formatted(email);
    }

    private static String login(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }
}
