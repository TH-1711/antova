package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.springframework.test.web.servlet.ResultActions;

/** Hàm dùng chung của các test mẫu kiểm và gói lĩnh vực. Chỉ gọi qua HTTP, không khai thêm bean hay cấu hình. */
abstract class TemplateTestSupport extends RoleTestSupport {

    static final String TEMPLATES = "/api/v1/templates";
    static final String PACKS = "/api/v1/field-packs";
    static final String LOSS_CASES = "/api/v1/loss-cases";
    static final String SOFTWARE = "Phần mềm";
    static final String HARDWARE = "Thiết bị";
    static final String SHARED_SOFTWARE_CASE = "00000000-0000-4000-8000-000000000101";
    static final String SHARED_HARDWARE_CASE = "00000000-0000-4000-8000-000000000102";
    static final String SIMILAR = "similar_contract_value";
    static final String REVENUE = "avg_revenue";
    static final String LESSON = "Bài học gốc.";

    String ownCase(String token, String title, String category) throws Exception {
        var body = "{\"title\":\"%s\",\"category\":\"%s\",\"reason\":\"Thiếu hồ sơ\",\"lesson\":\"%s\"}"
                .formatted(title, category, LESSON);
        var created = mvc.perform(json(LOSS_CASES, body).header("Authorization", token));
        return read(created.andExpect(status().isCreated()), "$.data.id");
    }

    static String nullable(String value) {
        return value == null ? "null" : quoted(value);
    }

    static String templateBody(String caseId, String title, String metric, String group, String op) {
        return "{\"lossCaseId\":%s,\"title\":%s,\"metric\":%s,\"requirementGroup\":%s,\"op\":%s}"
                .formatted(nullable(caseId), nullable(title), nullable(metric), nullable(group), nullable(op));
    }

    ResultActions createTemplate(String token, String body) throws Exception {
        return mvc.perform(json(TEMPLATES, body).header("Authorization", token));
    }

    /** Mẫu theo chỉ số, vừa soạn nên còn là bản nháp. Trả id. */
    String metricTemplate(String token, String caseId, String title, String metric, String op) throws Exception {
        var created = createTemplate(token, templateBody(caseId, title, metric, null, op));
        return read(created.andExpect(status().isCreated()), "$.data.id");
    }

    String groupTemplate(String token, String caseId, String title, String group) throws Exception {
        var created = createTemplate(token, templateBody(caseId, title, null, group, null));
        return read(created.andExpect(status().isCreated()), "$.data.id");
    }

    ResultActions updateTemplate(String token, String id, String body) throws Exception {
        return mvc.perform(json(put(TEMPLATES + "/" + id), body).header("Authorization", token));
    }

    ResultActions decide(String token, String id, String body) throws Exception {
        return mvc.perform(json(patch(TEMPLATES + "/" + id), body).header("Authorization", token));
    }

    void approve(String token, String id) throws Exception {
        decide(token, id, "{\"approved\":true}").andExpect(status().isOk());
    }

    void reject(String token, String id) throws Exception {
        decide(token, id, "{\"approved\":false}").andExpect(status().isOk());
    }

    ResultActions templates(String token) throws Exception {
        return fetch(TEMPLATES, token);
    }

    /** Bản mới nhất của gói một lĩnh vực. */
    ResultActions pack(String token, String category) throws Exception {
        return mvc.perform(get(PACKS).param("category", category).header("Authorization", token));
    }

    ResultActions pack(String token, String category, int version) throws Exception {
        var request = get(PACKS).param("category", category).param("version", String.valueOf(version));
        return mvc.perform(request.header("Authorization", token));
    }

    /** Trưởng phòng đăng nhập lại để token mang đúng vai LEAD. */
    String leadOf(String admin) throws Exception {
        var staff = staffOf(admin);
        var id = read(fetch(ME, staff), "$.data.id").toString();
        var email = read(fetch(ME, staff), "$.data.email").toString();
        var department = read(fetch("/api/v1/departments", admin), "$.data[0].id").toString();
        var body = "{\"role\":\"LEAD\",\"departmentId\":\"%s\"}".formatted(department);
        mvc.perform(json(patch("/api/v1/members/" + id), body).header("Authorization", admin))
                .andExpect(status().isOk());
        var login = "{\"email\":\"%s\",\"password\":\"matkhau123\"}".formatted(email);
        var signedIn = mvc.perform(json("/api/v1/auth/login", login)).andExpect(status().isOk());
        return "Bearer " + read(signedIn, "$.data.token");
    }
}
