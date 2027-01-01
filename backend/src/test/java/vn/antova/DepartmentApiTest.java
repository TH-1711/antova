package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** Phòng ban, và xếp người vào phòng. */
class DepartmentApiTest extends RoleTestSupport {

    private static final String DEPARTMENTS = "/api/v1/departments";
    private static final String MEMBERS = "/api/v1/members";

    @Test
    void congTyMoiCoSanTamPhong() throws Exception {
        var admin = register(newEmail());

        fetch(DEPARTMENTS, admin)
                .andExpect(jsonPath("$.data.length()").value(8))
                .andExpect(jsonPath("$.data[0].code").value("LEGAL"));
    }

    @Test
    void chiQuanTriThemPhongVaXemNguoi() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);

        fetch(DEPARTMENTS, staff).andExpect(status().isOk());
        fetch(MEMBERS, staff).andExpect(status().isForbidden());
        mvc.perform(json(DEPARTMENTS, "{\"name\":\"IT\"}").header("Authorization", staff))
                .andExpect(status().isForbidden());
        mvc.perform(json(DEPARTMENTS, "{\"name\":\"IT\"}").header("Authorization", admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("IT"));
    }

    @Test
    void xepTruongPhongVaMoiPhongChiMot() throws Exception {
        var admin = register(newEmail());
        var first = staffOf(admin);
        var second = staffOf(admin);
        var department = read(fetch(DEPARTMENTS, admin), "$.data[0].id").toString();

        assign(admin, idOf(first), "LEAD", department)
                .andExpect(jsonPath("$.data.role").value("LEAD"));
        fetch(ME, first).andExpect(jsonPath("$.data.departmentId").value(department));
        assign(admin, idOf(second), "LEAD", department)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("lead_taken"));
        assign(admin, idOf(admin), "STAFF", department)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("admin_role_fixed"));
    }

    @Test
    void khongXepDuocNguoiHayPhongCuaCongTyKhac() throws Exception {
        var admin = register(newEmail());
        var other = register(newEmail());
        var staff = idOf(staffOf(admin));
        var foreign = read(fetch(DEPARTMENTS, other), "$.data[0].id").toString();

        assign(admin, staff, "STAFF", foreign).andExpect(status().isNotFound());
        assign(other, staff, "STAFF", foreign).andExpect(status().isNotFound());
    }

    private String idOf(String token) throws Exception {
        return read(fetch(ME, token), "$.data.id").toString();
    }

    private ResultActions assign(String token, String member, String role, String department) throws Exception {
        var body = "{\"role\":\"%s\",\"departmentId\":\"%s\"}".formatted(role, department);
        return mvc.perform(json(patch(MEMBERS + "/" + member), body).header("Authorization", token));
    }
}
