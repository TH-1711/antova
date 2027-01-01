package vn.antova;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiClient.FactsResult;
import vn.antova.common.ai.AiClient.PdfPages;
import vn.antova.common.ai.AiClient.PdfText;
import vn.antova.common.ai.AiClient.PdfUnread;
import vn.antova.common.ai.AiClient.ProposedFact;
import vn.antova.common.persistence.AiMode;

/** Trích chỉ số từ file: chỉ trả đề xuất, không tự lưu. */
class CapabilityExtractionTest extends CapabilityTestSupport {

    @Test
    void traDeXuatKemTrangVaKhongLuuChiSo() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "hop-dong.pdf", pdf());
        when(aiClient.readPdf(any())).thenReturn(new PdfPages(
                List.of(new PdfText(3, "Giá trị: 1.200.000.000 VND", true)), List.of(new PdfUnread(4))));
        var fact = new ProposedFact("contract.similar_value", "HĐ 12", new BigDecimal("1200000000"), "VND", 3,
                "Giá trị: 1.200.000.000 VND", true);
        when(aiClient.extractFacts(anyList())).thenReturn(new FactsResult(AiMode.API, List.of(fact), 1));

        extract(file, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiMode").value("API"))
                .andExpect(jsonPath("$.data.facts[0].field").value("contract.similar_value"))
                .andExpect(jsonPath("$.data.facts[0].value").value(1200000000))
                .andExpect(jsonPath("$.data.facts[0].page").value(3))
                .andExpect(jsonPath("$.data.facts[0].scanned").value(true))
                .andExpect(jsonPath("$.data.dropped").value(1))
                .andExpect(jsonPath("$.data.unreadPages[0]").value(4));
        fetch(FACTS, token).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void fileCuaCongTyKhacLa404VaKhongGoiAi() throws Exception {
        var file = uploadedId(register(newEmail()), "a.pdf", pdf());

        extract(file, register(newEmail())).andExpect(status().isNotFound());

        verify(aiClient, never()).readPdf(any());
    }

    @Test
    void anhThiBaoLoiVaKhongGoiAi() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "a.png", bytes(PNG_HEAD, 64));

        extract(file, token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("file_not_pdf"));

        verify(aiClient, never()).readPdf(any());
    }

    private ResultActions extract(String fileId, String token) throws Exception {
        return mvc.perform(post(FILES + "/" + fileId + "/extractions").header("Authorization", token));
    }
}
