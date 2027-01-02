package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiClient;
import vn.antova.common.persistence.AiMode;

/** Kho nghiệp vụ phòng ban và việc hỏi phòng khác. */
class ConsultationApiTest extends RoleTestSupport {

    String admin;
    String legal;
    String finance;
    String[] departments = new String[2];

    @BeforeEach
    void company() throws Exception {
        admin = register(newEmail());
        for (var i = 0; i < departments.length; i++) {
            departments[i] = read(fetch("/api/v1/departments", admin), "$.data[" + i + "].id").toString();
        }
        legal = memberOf(departments[0], "LEAD");
        finance = memberOf(departments[1], "LEAD");
    }

    @Test
    void chiTruongPhongDuyetVaNguoiNgoaiPhongKhongDocDuoc() throws Exception {
        var staff = memberOf(departments[0], "STAFF");
        var document = add(staff, "Quy trình", "Bản một");

        act(staff, document, "approvals").andExpect(status().isForbidden());
        act(finance, document, "approvals").andExpect(status().isNotFound());
        fetch(documentsOf(departments[0]), finance).andExpect(status().isNotFound());
        act(legal, document, "approvals").andExpect(jsonPath("$.data.status").value("APPROVED"));
    }

    @Test
    void duyetBanMoiThiBanCuNgungDung() throws Exception {
        var first = add(legal, "Quy trình", "Bản một");
        act(legal, first, "approvals").andExpect(status().isOk());
        var second = add(legal, "quy trình", "Bản hai");
        act(legal, second, "approvals").andExpect(jsonPath("$.data.version").value(2));

        fetch(documentsOf(departments[0]), legal)
                .andExpect(jsonPath("$.data[?(@.id=='%s')].status".formatted(first)).value("RETIRED"));
    }

    @Test
    void nguoiPhongKhacChiThayTaiLieuDaDuyetDangChiaSeVaConHan() throws Exception {
        var open = add(legal, "Đã chia sẻ", "Nội dung");
        var closed = add(legal, "Không chia sẻ", "Bí mật");
        var old = add(legal, "Hết hạn", "Cũ", "2020-01-01");
        var draft = add(legal, "Chưa duyệt", "Nháp");
        for (var document : new String[] {open, closed, old}) {
            act(legal, document, "approvals").andExpect(status().isOk());
        }
        share(legal, draft).andExpect(status().isConflict());
        share(finance, open).andExpect(status().isNotFound());
        share(legal, open).andExpect(jsonPath("$.data.shared").value(true));
        share(legal, old).andExpect(status().isOk());

        var url = "/api/v1/departments/" + departments[0] + "/shared-documents";
        fetch(url, finance)
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].title").value("Đã chia sẻ"))
                .andExpect(jsonPath("$.data[0].content").doesNotExist());
    }

    @Test
    void chiTaiLieuDuocChiaSeMoiToiAiVaLichSuLaCuaRieng() throws Exception {
        var open = add(legal, "Đã chia sẻ", "Xin bảo lãnh trước 5 ngày");
        var closed = add(legal, "Không chia sẻ", "Bí mật");
        act(legal, open, "approvals").andExpect(status().isOk());
        act(legal, closed, "approvals").andExpect(status().isOk());
        share(legal, open).andExpect(status().isOk());
        when(aiClient.consult(any())).thenReturn(new AiClient.ConsultResult(
                AiMode.MOCK, true, "Trước 5 ngày", List.of(new AiClient.ConsultQuote(open, "trước 5 ngày"))));

        ask(finance, departments[0]).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.found").value(true))
                .andExpect(jsonPath("$.data.citations[0].title").value("Đã chia sẻ"));

        var sent = ArgumentCaptor.forClass(Object.class);
        verify(aiClient).consult(sent.capture());
        assertThat(sent.getValue().toString()).contains("trước 5 ngày").doesNotContain("Bí mật");
        var history = "/api/v1/consultations?departmentId=" + departments[0];
        fetch(history, finance).andExpect(jsonPath("$.data.length()").value(1));
        fetch(history, admin).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void khongCoCanCuThiNoiKhongVaKhongNhanNguonLa() throws Exception {
        ask(finance, departments[0]).andExpect(jsonPath("$.data.found").value(false));
        verify(aiClient, never()).consult(any());

        var open = add(legal, "Đã chia sẻ", "Nội dung");
        act(legal, open, "approvals").andExpect(status().isOk());
        share(legal, open).andExpect(status().isOk());
        when(aiClient.consult(any())).thenReturn(new AiClient.ConsultResult(
                AiMode.API, true, "Bịa", List.of(new AiClient.ConsultQuote("khac", "câu lạ"))));

        ask(finance, departments[0]).andExpect(jsonPath("$.data.found").value(false))
                .andExpect(jsonPath("$.data.citations.length()").value(0));
    }

    private ResultActions ask(String token, String department) throws Exception {
        var body = "{\"departmentId\":\"%s\",\"question\":\"Xin bảo lãnh khi nào?\"}".formatted(department);
        return mvc.perform(json("/api/v1/consultations", body).header("Authorization", token));
    }

    private ResultActions share(String token, String document) throws Exception {
        var request = json(patch("/api/v1/department-documents/" + document), "{\"shared\":true}");
        return mvc.perform(request.header("Authorization", token));
    }

    private static String documentsOf(String department) {
        return "/api/v1/departments/" + department + "/documents";
    }

    private String add(String token, String title, String content) throws Exception {
        return add(token, title, content, null);
    }

    private String add(String token, String title, String content, String expiresOn) throws Exception {
        var expiry = expiresOn == null ? "null" : "\"" + expiresOn + "\"";
        var body = "{\"title\":\"%s\",\"content\":\"%s\",\"expiresOn\":%s}".formatted(title, content, expiry);
        var created = mvc.perform(json(documentsOf(departments[0]), body).header("Authorization", token))
                .andExpect(status().isCreated());
        return read(created, "$.data.id").toString();
    }

    private ResultActions act(String token, String document, String action) throws Exception {
        var url = "/api/v1/department-documents/" + document + "/" + action;
        return mvc.perform(post(url).header("Authorization", token));
    }

    private String memberOf(String department, String role) throws Exception {
        var token = staffOf(admin);
        var id = read(fetch(ME, token), "$.data.id").toString();
        var body = "{\"role\":\"%s\",\"departmentId\":\"%s\"}".formatted(role, department);
        mvc.perform(json(patch("/api/v1/members/" + id), body).header("Authorization", admin))
                .andExpect(status().isOk());
        return token;
    }
}
