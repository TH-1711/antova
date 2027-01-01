package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.aihub.dto.ScoreInput;
import vn.antova.common.ai.AiClient.ScoreResult;

/** Công ty mới đi trọn luồng bằng dữ liệu mẫu. Phần chấm 720 &lt; 900 được kiểm trong ai-service. */
class SampleFlowTest extends SampleFlowTestSupport {

    @Test
    void timDuocGoiMauTheoMa() throws Exception {
        fetch("/api/v1/tenders?q=" + SAMPLE_CODE, register(newEmail()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(SAMPLE_TENDER_ID.toString()))
                .andExpect(jsonPath("$.data[0].code").value(SAMPLE_CODE));
    }

    @Test
    void congTyMoiDiTronLuongVaChamDuocVoiNguongCuaMau() throws Exception {
        var token = register(newEmail());
        extractionReturnsTheMock();

        saveSampleDocument(token).andExpect(status().isOk());
        var requirementIds = extractedRequirementIds(token);
        assertThat(requirementIds).hasSize(2);
        fetch(SAMPLE_TENDER + "/document/pages/51", token).andExpect(status().isOk());
        confirmedSampleFact(token);
        var bid = sampleBid(token);
        uploadSampleFiles(bid, token);
        fetch(bid + "/files", token).andExpect(jsonPath("$.data.length()").value(4));

        for (var id : requirementIds) {
            confirmRequirement(id, token).andExpect(status().isOk());
        }
        scoreSample(token);

        assertScoreInput(requirementIds);
    }

    /** Lưu HSMT đã tự trích, nên chuỗi mẫu không được gọi trích thêm lần nữa. */
    @Test
    void luuHsmtLaTuTrich() throws Exception {
        var token = register(newEmail());
        extractionReturnsTheMock();

        saveSampleDocument(token).andExpect(status().isOk());

        extractedRequirementIds(token);
        fetch(SAMPLE_TENDER + "/extractions", token).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void chiSoKhongCoMinhChungThiKhongXacNhanDuoc() throws Exception {
        var token = register(newEmail());
        var id = factId(token, """
                {"kind":"CONTRACT","name":"[Mẫu]","field":"contract.similar_value","value":720000000,"unit":"VND"}
                """);

        confirm(id, token).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("evidence_required"));
    }

    @Test
    void fileChuKhongLamMinhChungDuoc() throws Exception {
        var name = "2-hop_dong_tuong_tu.txt";

        upload(register(newEmail()), name, sampleFile(name))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("file_type_not_allowed"));
    }

    @Test
    void theoGoiLanHaiBaoTrungChuKhongTaoThem() throws Exception {
        var token = register(newEmail());
        sampleBid(token);

        mvc.perform(post(SAMPLE_TENDER + "/bids").header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("bid_exists"));
        fetch(SAMPLE_TENDER + "/bids", token).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void nhanVienKhongVaoDuocKhoNangLucNhungTaiDuocFileHoSo() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);

        fetch(FACTS, staff).andExpect(status().isForbidden());
        upload(staff, "[Mẫu].pdf", pdf()).andExpect(status().isForbidden());
        var bid = sampleBid(staff);
        uploadSampleFiles(bid, staff);
        fetch(bid + "/files", admin).andExpect(jsonPath("$.data.length()").value(4));
    }

    private ResultActions confirmRequirement(String id, String token) throws Exception {
        var url = "/api/v1/requirements/" + id;
        return mvc.perform(json(patch(url), "{\"confirmed\":true}").header("Authorization", token));
    }

    private void scoreSample(String token) throws Exception {
        when(aiClient.score(eq(SAMPLE_TENDER_ID.toString()), anyList(), anyList()))
                .thenReturn(new ScoreResult(SAMPLE_TENDER_ID.toString(), List.of(), "chua_nop_duoc"));
        var body = "{\"dossier_id\":\"%s\"}".formatted(SAMPLE_TENDER_ID);
        mvc.perform(json("/api/v1/score", body).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conclusion").value("chua_nop_duoc"));
    }

    @SuppressWarnings("unchecked")
    private void assertScoreInput(List<String> requirementIds) {
        ArgumentCaptor<List<ScoreInput.Threshold>> thresholds = ArgumentCaptor.forClass(List.class);
        ArgumentCaptor<List<ScoreInput.Fact>> facts = ArgumentCaptor.forClass(List.class);
        verify(aiClient).score(eq(SAMPLE_TENDER_ID.toString()), thresholds.capture(), facts.capture());
        verify(aiClient, never()).score(eq(TENDER_ID.toString()), anyList(), anyList());

        assertThat(thresholds.getValue()).extracting(t -> t.id().toString())
                .containsExactlyInAnyOrderElementsOf(requirementIds);
        var contract = thresholds.getValue().stream().filter(t -> t.page() == 51).findFirst().orElseThrow();
        assertThat(contract.metric()).isEqualTo("similar_contract_value");
        assertThat(contract.op()).isEqualTo(">=");
        assertThat(contract.value()).isEqualByComparingTo("900000000");
        assertThat(contract.unit()).isEqualTo("VND");
        assertThat(facts.getValue()).singleElement().satisfies(f -> {
            assertThat(f.field()).isEqualTo("contract.similar_value");
            assertThat(f.value()).isEqualByComparingTo(new BigDecimal("720000000"));
            assertThat(f.missingDocs()).isEmpty();
        });
    }
}
