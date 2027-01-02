package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.aihub.dto.AgentRunView;
import vn.antova.aihub.dto.CitationData;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.persistence.AiMode;

/** Dùng chung cho các test của phiên agent: chuẩn bị yêu cầu đã xếp nhóm, mở phiên, dựng ảnh chụp của ai-service. */
abstract class AgentSessionTestSupport extends DossierTestSupport {

    static final AgentRunView.Problem NOTE = new AgentRunView.Problem(
            "REVIEWER_NOTE", "SUGGESTION", 20, "Nêu rõ hợp đồng", "Nêu rõ hợp đồng",
            new AgentRunView.LossCase("c1", "Ca của mình", "Thiếu hợp đồng", "Đối chiếu trước"));

    static final String GROUP = "tai_chinh";
    static final String DRAFT_KIND = "{\"kind\":\"DRAFT\"}";
    static final List<String> DECIDE = List.of("APPROVE", "RETURN");

    String extract(String token, boolean grouped) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement("Doanh thu", ">= 5 tỷ", 1, "Doanh thu tối thiểu", "Gây loại",
                        "avg_revenue", ">=", new BigDecimal("5000000000"), "VND", grouped ? GROUP : null,
                        true, null),
                new ExtractedRequirement("Bảo lãnh dự thầu", ">= 150 ngày", 3, "Hiệu lực 150 ngày", "Gây loại"))));
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        return location;
    }

    List<String> confirmAll(String location, String token) throws Exception {
        List<String> ids = JsonPath.read(
                read(location, token).andReturn().getResponse().getContentAsString(), "$.data.requirements[*].id");
        for (var id : ids) {
            var confirm = json(patch("/api/v1/requirements/" + id), "{\"confirmed\":true}");
            mvc.perform(confirm.header("Authorization", token)).andExpect(status().isOk());
        }
        return ids;
    }

    ResultActions open(String bid, String token) throws Exception {
        return mvc.perform(json(bid + "/agent-sessions", DRAFT_KIND).header("Authorization", token));
    }

    static String idOf(ResultActions opened) throws Exception {
        return JsonPath.read(opened.andReturn().getResponse().getContentAsString(), "$.data.id");
    }

    static AgentRunView view(UUID id, boolean busy, String interaction, AgentRunView.Task... tasks) {
        var plan = new AgentRunView.Plan(
                List.of(new AgentRunView.Assignment("finance", "Viết theo hướng cần bổ sung")),
                List.of(new AgentRunView.Skip("people", "Không có yêu cầu nhân sự", 0)), false);
        var summary = new AgentRunView.Summary("Một phần chờ duyệt.", List.of("Xem bản nháp rồi duyệt"), false);
        return new AgentRunView(id, UUID.randomUUID(), AiMode.MOCK, busy, interaction, List.of(tasks), plan, summary);
    }

    static AgentRunView.Task waiting(String agent, String section) {
        return task(agent, section, "WAITING_USER", "Bản của " + agent, "DECISION", DECIDE, null);
    }

    static AgentRunView.Task running(String agent, String section) {
        return task(agent, section, "RUNNING", null, "NONE", List.of(), "WRITE");
    }

    static AgentRunView.Task approved(String agent, String section) {
        return task(agent, section, "DONE", "Bản của " + agent, "NONE", List.of(), null);
    }

    static AgentRunView.Task task(
            String agent, String section, String status, String draft, String interaction, List<String> actions,
            String step) {
        return new AgentRunView.Task(
                agent, section, status, 1, draft, List.of(new CitationData(20, "Doanh thu tối thiểu")), List.of(NOTE),
                List.of(), null, null, interaction, actions, step,
                List.of(new AgentRunView.Consult(
                        "finance", "CONTRACT", "Hợp đồng lớn nhất?", "ANSWERED", "1,2 tỷ", "Tài chính có dữ liệu")));
    }

    /** Agent đang chờ người trả lời một câu về hợp đồng, ở bản version. */
    static AgentRunView.Task asking(String agent, int version, AgentRunView.Consult... consults) {
        var question = new AgentRunView.Question("CONTRACT", "Hợp đồng tương tự lớn nhất là hợp đồng nào?", 12);
        return new AgentRunView.Task(
                agent, "COVER_LETTER", "WAITING_USER", version, null, List.of(), List.of(), List.of(question), null,
                null, "ANSWER", List.of("ANSWER", "RETURN"), null, List.of(consults));
    }
}
