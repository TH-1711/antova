package vn.antova;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.persistence.AiMode;

/** AI Manager đề xuất task từ yêu cầu HSMT. */
class TaskPlanTest extends RoleTestSupport {

    private static final String PROPOSALS = "/api/v1/tasks/proposals";

    @Test
    void deXuatMoiPhongMotTaskVaChuaGui() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                requirement("Hợp đồng tương tự", 1), requirement("Bảo lãnh dự thầu", 2),
                requirement("Nhân sự chủ chốt", 3), requirement("Yêu cầu lạ", 4))));
        var admin = register(newEmail());
        saveDocument(admin, "Trang 1");
        var created = mvc.perform(post(TENDER + "/bids").header("Authorization", admin));
        var body = "{\"bidId\":\"" + read(created, "$.data.id") + "\"}";

        mvc.perform(json(PROPOSALS, body).header("Authorization", staffOf(admin))).andExpect(status().isForbidden());
        mvc.perform(json(PROPOSALS, body).header("Authorization", admin))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.length()").value(4))
                .andExpect(jsonPath("$.data[0].status").value("PROPOSED"));
        mvc.perform(json(PROPOSALS, body).header("Authorization", admin))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void chuaCoYeuCauThiBaoRo() throws Exception {
        var admin = register(newEmail());
        var created = mvc.perform(post(TENDER + "/bids").header("Authorization", admin));
        var body = "{\"bidId\":\"" + read(created, "$.data.id") + "\"}";

        mvc.perform(json(PROPOSALS, body).header("Authorization", admin))
                .andExpect(jsonPath("$.error.code").value("no_requirements"));
    }

    @Test
    void doiThieuPhongThiYeuCauCuaPhongDoKhongBiMatVaGiaoDuocChoPhongKhac() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                requirement("Tư cách pháp lý", 1), requirement("Doanh thu", 2))));
        var admin = register(newEmail());
        saveDocument(admin, "Trang 1");
        var bid = read(mvc.perform(post(TENDER + "/bids").header("Authorization", admin)), "$.data.id").toString();
        var preparing = json(patch("/api/v1/bids/" + bid), "{\"status\":\"PREPARING\"}");
        mvc.perform(preparing.header("Authorization", admin)).andExpect(status().isOk());
        var finance = read(fetch("/api/v1/departments", admin), "$.data[1].id").toString();
        var hub = "{\"bidId\":\"%s\",\"agents\":[{\"departmentId\":\"%s\"}]}".formatted(bid, finance);
        mvc.perform(json("/api/v1/hubs", hub).header("Authorization", admin)).andExpect(status().isCreated());
        mvc.perform(json(PROPOSALS, "{\"bidId\":\"" + bid + "\"}").header("Authorization", admin))
                .andExpect(jsonPath("$.data.length()").value(1));

        var url = "/api/v1/hubs/" + bid;
        fetch(url + "/unclaimed", admin)
                .andExpect(jsonPath("$.data[0].departmentCode").value("LEGAL"))
                .andExpect(jsonPath("$.data[0].requirements[0].name").value("Tư cách pháp lý"));
        var assign = "{\"departmentCode\":\"LEGAL\",\"departmentId\":\"%s\"}".formatted(finance);
        mvc.perform(json(url + "/unclaimed-tasks", assign).header("Authorization", admin))
                .andExpect(status().isCreated());
        fetch(url + "/unclaimed", admin).andExpect(jsonPath("$.data.length()").value(0));
    }

    private static ExtractedRequirement requirement(String name, int page) {
        return new ExtractedRequirement(name, "Theo HSMT", page, "Câu trích", "Gây loại");
    }
}
