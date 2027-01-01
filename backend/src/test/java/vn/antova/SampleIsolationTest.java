package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** REL-02: dữ liệu mẫu của công ty A nằm trên gói dùng chung, công ty B không được thấy gì của nó. */
class SampleIsolationTest extends SampleFlowTestSupport {

    @Test
    void congTyKhacKhongThayHsmtVaYeuCauCuaDuLieuMau() throws Exception {
        var a = register(newEmail());
        var b = register(newEmail());
        extractionReturnsTheMock();
        saveSampleDocument(a).andExpect(status().isOk());
        var requirementId = extractedRequirementIds(a).getFirst();

        fetch(SAMPLE_TENDER + "/document", b).andExpect(jsonPath("$.data.pageCount").value(0));
        fetch(SAMPLE_TENDER + "/document/pages/51", b).andExpect(status().isNotFound());
        fetch(SAMPLE_TENDER + "/extractions", b).andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(json(patch("/api/v1/requirements/" + requirementId), "{\"confirmed\":true}")
                        .header("Authorization", b))
                .andExpect(status().isNotFound());
    }

    @Test
    void congTyKhacKhongThayFileVaChiSoCuaDuLieuMau() throws Exception {
        var a = register(newEmail());
        var b = register(newEmail());
        var factId = confirmedSampleFact(a);
        var evidenceId = (String) read(fetch(FILES, a), "$.data[0].id");
        var bid = sampleBid(a);
        uploadSampleFiles(bid, a);
        var fileId = (String) read(fetch(bid + "/files", a), "$.data[0].id");

        fetch(FACTS, b).andExpect(jsonPath("$.data.length()").value(0));
        fetch(FILES, b).andExpect(jsonPath("$.data.length()").value(0));
        fetch(FILES + "/" + evidenceId + "/content", b).andExpect(status().isNotFound());
        confirm(factId, b).andExpect(status().isNotFound());
        fetch(SAMPLE_TENDER + "/bids", b).andExpect(jsonPath("$.data.length()").value(0));
        fetch(bid + "/files", b).andExpect(status().isNotFound());
        fetch(bid + "/files/" + fileId + "/content", b).andExpect(status().isNotFound());
        upload(bid, "chen.txt", text("của công ty B"), b).andExpect(status().isNotFound());
    }
}
