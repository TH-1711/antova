package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import vn.antova.common.ai.AiClient;
import vn.antova.common.persistence.AiMode;

/** Số liệu chung của gói và gửi cả loạt. */
class HubFactTest extends HubTestSupport {

    private static final String MANUAL = "{\"kind\":\"FINANCE\",\"name\":\"Doanh thu\",\"amount\":25}";

    @Test
    void moiLanChotTangPhienBanVaChotBangTrongDuoc() throws Exception {
        createHub(admin, hubBody(bid, departments.get(0))).andExpect(status().isCreated());

        confirmFacts(admin, bid, MANUAL).andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.items.length()").value(1));
        confirmFacts(admin, bid, "").andExpect(jsonPath("$.data.version").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(0));
        confirmFacts(legal, bid, MANUAL).andExpect(status().isForbidden());
        confirmFacts(admin, bid, "{\"name\":\"Thiếu loại\"}").andExpect(status().isBadRequest());
        mvc.perform(get(HUBS + "/" + bid + "/facts").header("Authorization", finance))
                .andExpect(status().isForbidden());
        mvc.perform(get(HUBS + "/" + bid + "/facts").header("Authorization", register(newEmail())))
                .andExpect(status().isNotFound());
    }

    @Test
    void chuaChotThiKhongGuiDuocVaGuiMotLanThoi() throws Exception {
        createHub(admin, hubBody(bid, departments.get(0), departments.get(1))).andExpect(status().isCreated());
        var first = taskId(admin, bid, departments.get(0));
        var second = taskId(admin, bid, departments.get(1));

        dispatch(bid, first, second).andExpect(jsonPath("$.error.code").value("facts_not_confirmed"));
        verify(aiClient, never()).workPackage(any());

        confirmFacts(admin, bid, MANUAL).andExpect(status().isOk());
        dispatch(anotherBid(), first).andExpect(status().is4xxClientError());
        dispatch(bid, first, second).andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.length()").value(2));
        dispatch(bid, first, second).andExpect(jsonPath("$.error.code").value("wrong_state"));
        waitForTask(first, "REVIEW");
        waitForTask(second, "REVIEW");

        var input = ArgumentCaptor.forClass(Object.class);
        verify(aiClient, org.mockito.Mockito.times(2)).workPackage(input.capture());
        assertThat(input.getValue().toString()).contains("Doanh thu");
    }

    @Test
    void goiCoHubThiBaiCuaPhapCheVaoMucNangLuc() throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(
                new AiClient.ExtractResult(AiMode.MOCK, List.of(
                new AiClient.ExtractedRequirement("Giấy phép", "Còn hiệu lực", 1, "Câu trích", "Gây loại"))));
        when(aiClient.workPackage(any())).thenReturn(new AiClient.WorkResult(AiMode.MOCK, "Giấy tờ pháp lý.",
                List.of(), List.of(new AiClient.Source(1, "Câu trích")), List.of(), List.of(), List.of()));
        saveDocument(admin, "Trang 1");
        createHub(admin, hubBody(bid, departments.get(0))).andExpect(status().isCreated());
        confirmFacts(admin, bid, "").andExpect(status().isOk());
        var task = taskId(admin, bid, departments.get(0));
        dispatch(bid, task).andExpect(status().isAccepted());
        waitForTask(task, "REVIEW");

        send(admin, task, "reviews", "{\"decision\":\"APPROVE\"}").andExpect(status().isOk());

        fetch("/api/v1/bids/" + bid + "/drafts", admin)
                .andExpect(jsonPath("$.data[0].kind").value("CAPABILITY"))
                .andExpect(jsonPath("$.data.length()").value(1));
    }

    private org.springframework.test.web.servlet.ResultActions dispatch(String bidId, String... tasks)
            throws Exception {
        var ids = String.join("\",\"", tasks);
        var body = "{\"taskIds\":[\"" + ids + "\"]}";
        return mvc.perform(json(HUBS + "/" + bidId + "/dispatches", body).header("Authorization", admin));
    }
}
