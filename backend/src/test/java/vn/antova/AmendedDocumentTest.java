package vn.antova;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.antova.common.ai.AiClient.ChangedPage;
import vn.antova.common.ai.AiClient.ChangedPart;
import vn.antova.common.ai.AiClient.DiffResult;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.persistence.AiMode;

/** HSMT sửa đổi: chỉ gửi mục đổi cho AI, yêu cầu ở mục không đổi giữ nguyên xác nhận. */
class AmendedDocumentTest extends ApiTestSupport {

    private static final String EXTRACTIONS = TENDER + "/extractions";
    private static final String GROUP = "tai_chinh";
    private static final ExtractedRequirement TURNOVER = requirement("Doanh thu", "Doanh thu 5 tỷ");
    private static final ExtractedRequirement SECURITY = requirement("Bảo đảm", "Bảo đảm 50 triệu");

    @Test
    void chiTrichLaiMucDoiVaGiuXacNhan() throws Exception {
        var token = firstReading();
        when(aiClient.diffDocument(anyList(), anyList(), anyList())).thenReturn(new DiffResult(
                List.of(new ChangedPart("Bảo đảm 70 triệu", 1, "CHANGED")),
                List.of(new ChangedPage(1, "Bảo đảm 70 triệu")),
                Arrays.asList(null, 1)));
        when(aiClient.extractChanged(anyString(), anyList())).thenReturn(new ExtractResult(
                AiMode.MOCK, List.of(requirement("Bảo đảm", "Bảo đảm 70 triệu"))));

        saveDocument(token, "Bản sửa");

        // Yêu cầu xếp theo trang rồi tên: Bảo đảm đứng trước Doanh thu, nên trang null là của Bảo đảm.
        mvc.perform(get(EXTRACTIONS).header("Authorization", token))
                .andExpect(jsonPath("$.data[0].requirements[0].quote").value("Bảo đảm 70 triệu"))
                .andExpect(jsonPath("$.data[0].requirements[0].confirmed").value(false))
                .andExpect(jsonPath("$.data[0].requirements[1].confirmed").value(true))
                .andExpect(jsonPath("$.data[0].requirements[1].group").value(GROUP))
                .andExpect(jsonPath("$.data[0].changes[0].status").value("CHANGED"));
        verify(aiClient, times(1)).extractRequirements(anyString(), anyList());
    }

    @Test
    void khongDoiGiThiKhongGoiMoHinh() throws Exception {
        var token = firstReading();
        when(aiClient.diffDocument(anyList(), anyList(), anyList()))
                .thenReturn(new DiffResult(List.of(), List.of(), List.of(1, 1)));

        saveDocument(token, "Bản cũ");

        mvc.perform(get(EXTRACTIONS).header("Authorization", token))
                .andExpect(jsonPath("$.data[0].requirements.length()").value(2))
                .andExpect(jsonPath("$.data[0].changes.length()").value(0));
        verify(aiClient, never()).extractChanged(anyString(), anyList());
    }

    /** Trích hai yêu cầu và xác nhận cả hai. */
    private String firstReading() throws Exception {
        var token = register(newEmail());
        when(aiClient.extractRequirements(anyString(), anyList()))
                .thenReturn(new ExtractResult(AiMode.MOCK, List.of(TURNOVER, SECURITY)));
        saveDocument(token, "Bản cũ");
        var body = mvc.perform(get(EXTRACTIONS).header("Authorization", token))
                .andReturn().getResponse().getContentAsString();
        List<String> ids = JsonPath.read(body, "$.data[0].requirements[*].id");
        for (var id : ids) {
            mvc.perform(json(patch("/api/v1/requirements/" + id), "{\"confirmed\":true}")
                            .header("Authorization", token))
                    .andExpect(status().isOk());
        }
        return token;
    }

    private static ExtractedRequirement requirement(String name, String quote) {
        return new ExtractedRequirement(name, "Phải đáp ứng", 1, quote, "Gây loại",
                null, null, null, null, GROUP, true, null);
    }
}
