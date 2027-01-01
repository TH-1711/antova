package vn.antova;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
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

    private static ExtractedRequirement requirement(String name, int page) {
        return new ExtractedRequirement(name, "Theo HSMT", page, "Câu trích", "Gây loại");
    }
}
