package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import vn.antova.common.ai.AiClient;
import vn.antova.common.persistence.AiMode;

/** Kết quả task được Bid Manager duyệt trở thành bản đã duyệt trong hồ sơ. */
class TaskDossierTest extends RoleTestSupport {

    private static final String TASKS = "/api/v1/tasks";

    @Test
    void duyetKetQuaThiCoBanDaDuyetCuaMuc() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new AiClient.ExtractResult(
                AiMode.MOCK, List.of(new AiClient.ExtractedRequirement(
                        "Hợp đồng tương tự", "Theo HSMT", 1, "Câu trích", "Gây loại"))));
        when(aiClient.workPackage(any())).thenReturn(new AiClient.WorkResult(AiMode.MOCK, "Có hợp đồng tương tự.",
                List.of(), List.of(new AiClient.Source(1, "Câu trích")), List.of(), List.of(), List.of()));
        var admin = register(newEmail());
        saveDocument(admin, "Trang 1");
        var bid = read(mvc.perform(post(TENDER + "/bids").header("Authorization", admin)), "$.data.id").toString();
        var body = "{\"bidId\":\"" + bid + "\"}";
        var task = read(mvc.perform(json(TASKS + "/proposals", body).header("Authorization", admin)),
                "$.data[0].id").toString();
        mvc.perform(post(TASKS + "/" + task + "/dispatches").header("Authorization", admin))
                .andExpect(status().isOk());
        waitForReview(task, admin);

        mvc.perform(json(TASKS + "/" + task + "/reviews", "{\"decision\":\"APPROVE\"}").header("Authorization", admin))
                .andExpect(jsonPath("$.data.status").value("DONE"));

        fetch("/api/v1/bids/" + bid + "/drafts", admin)
                .andExpect(jsonPath("$.data[0].kind").value("CAPABILITY"))
                .andExpect(jsonPath("$.data[0].review").value("APPROVED"))
                .andExpect(jsonPath("$.data[0].content").value("Có hợp đồng tương tự."))
                .andExpect(jsonPath("$.data[0].citations[0].quote").value("Câu trích"));
        fetch("/api/v1/approvals?bidId=" + bid, admin).andExpect(jsonPath("$.data[0].gate").value(3));
    }

    private void waitForReview(String task, String token) throws Exception {
        var deadline = System.nanoTime() + WAIT_CEILING.toNanos();
        var seen = "";
        while (!seen.equals("REVIEW") && System.nanoTime() < deadline) {
            Thread.sleep(50);
            seen = read(fetch(TASKS + "/" + task, token), "$.data.status").toString();
        }
        assertThat(seen).isEqualTo("REVIEW");
    }
}
