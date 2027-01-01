package vn.antova;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import java.util.List;
import org.junit.jupiter.api.Test;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.persistence.AiMode;

/** Lưu HSMT thì tự trích yêu cầu, không phải bấm thêm. */
class ExtractionAfterSaveTest extends ApiTestSupport {

    private static final String EXTRACTIONS = TENDER + "/extractions";

    @Test
    void luuHsmtThiTuTrich() throws Exception {
        var token = register(newEmail());
        when(aiClient.extractRequirements(anyString(), anyList()))
                .thenReturn(new ExtractResult(AiMode.MOCK, List.of()));

        saveDocument(token, "Trang một");

        mvc.perform(get(EXTRACTIONS).header("Authorization", token))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].status").value("DONE"));
    }

    @Test
    void lanTruocLoiThiKhongTuChayLai() throws Exception {
        var token = register(newEmail());
        when(aiClient.extractRequirements(anyString(), anyList())).thenThrow(new IllegalStateException("AI hỏng"));
        saveDocument(token, "Trang một");

        saveDocument(token, "Trang hai");

        mvc.perform(get(EXTRACTIONS).header("Authorization", token))
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].status").value("FAILED"));
    }
}
