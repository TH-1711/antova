package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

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

    private static String documentsOf(String department) {
        return "/api/v1/departments/" + department + "/documents";
    }

    private String add(String token, String title, String content) throws Exception {
        var body = "{\"title\":\"%s\",\"content\":\"%s\"}".formatted(title, content);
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
