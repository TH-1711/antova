package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** Agent của từng phòng và quyền sửa. */
class AgentApiTest extends RoleTestSupport {

    private static final String AGENTS = "/api/v1/agents";

    @Test
    void moiPhongCoSanMotAgent() throws Exception {
        var admin = register(newEmail());

        fetch(AGENTS, admin)
                .andExpect(jsonPath("$.data.length()").value(8))
                .andExpect(jsonPath("$.data[0].name").value("Agent Pháp chế"))
                .andExpect(jsonPath("$.data[0].actions[0]").value("A02"))
                .andExpect(jsonPath("$.data[0].editable").value(true));
    }

    @Test
    void truongPhongChiSuaAgentPhongMinh() throws Exception {
        var admin = register(newEmail());
        var lead = staffOf(admin);
        var own = read(fetch(AGENTS, admin), "$.data[0].departmentId").toString();
        var other = read(fetch(AGENTS, admin), "$.data[1].departmentId").toString();
        var leadId = read(fetch(ME, lead), "$.data.id").toString();
        var assignment = "{\"role\":\"LEAD\",\"departmentId\":\"%s\"}".formatted(own);
        mvc.perform(json(patch("/api/v1/members/" + leadId), assignment).header("Authorization", admin))
                .andExpect(status().isOk());

        save(lead, own, "A02").andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Pháp lý"));
        save(lead, other, "A03").andExpect(status().isForbidden());
        save(staffOf(admin), own, "A02").andExpect(status().isForbidden());
        fetch(AGENTS, admin).andExpect(jsonPath("$.data[0].ownerName").value("Lan"));
    }

    @Test
    void khongNhanLuaChonNgoaiDanhMucVaPhongCuaCongTyKhac() throws Exception {
        var admin = register(newEmail());
        var own = read(fetch(AGENTS, admin), "$.data[0].departmentId").toString();

        save(admin, own, "A10")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("unknown_option"));
        save(register(newEmail()), own, "A02").andExpect(status().isNotFound());
    }

    private ResultActions save(String token, String department, String action) throws Exception {
        var body = """
                {"name":"Pháp lý","icon":"shield","description":"Hồ sơ pháp lý","actions":["%s"],
                 "dataScopes":["CAPABILITY"],"tools":["CHECK_EXPIRY"],"steps":["DRAFT"],"rules":"","enabled":true}
                """.formatted(action);
        return mvc.perform(json(put(AGENTS + "/" + department), body).header("Authorization", token));
    }
}
