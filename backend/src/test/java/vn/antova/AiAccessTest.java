package vn.antova;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import vn.antova.common.persistence.AiMode;

/** AI thật chỉ chạy cho công ty được duyệt, ở cả bốn tính năng AI. */
class AiAccessTest extends AiFeatureTestSupport {

    private Account account;

    @BeforeEach
    void congTyDaCoGoiDuThau() throws Exception {
        account = newAccount();
    }

    @ParameterizedTest
    @EnumSource
    void cheDoApiThiCongTyChuaDuyetBiChan(Feature feature) throws Exception {
        aiAccess.remember(AiMode.API);
        call(feature, account).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error.code").value("ai_not_enabled"))
                .andExpect(jsonPath("$.error.message").value(
                        "Tính năng AI chưa được bật cho công ty của bạn. Liên hệ ANTOVA để được bật."));
        assertNothingStarted(feature);
    }

    @ParameterizedTest
    @EnumSource
    void chuaBietCheDoThiChanMaKhongNoiLaChuaDuyet(Feature feature) throws Exception {
        aiAccess.forget();
        call(feature, account).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("ai_not_ready"))
                .andExpect(jsonPath("$.error.message").value(
                        "Chưa kết nối được dịch vụ AI. Vui lòng thử lại sau ít giây."));
        assertNothingStarted(feature);
    }

    @ParameterizedTest
    @EnumSource
    void cheDoApiThiCongTyDuocDuyetChayNhuTruoc(Feature feature) throws Exception {
        account = approvedAccount(APPROVED_COMPANY);
        aiAccess.remember(AiMode.API);
        stubAi(AiMode.API, true);
        runAndExpect(feature, "API");
    }

    @ParameterizedTest
    @EnumSource
    void cheDoMockThiMoiCongTyDungDuoc(Feature feature) throws Exception {
        stubAi(AiMode.MOCK, false);
        runAndExpect(feature, "MOCK");
    }

    @ParameterizedTest
    @EnumSource
    void guiIdCongTyDaDuyetTrongRequestThiVoTacDung(Feature feature) throws Exception {
        aiAccess.remember(AiMode.API);
        var body = feature.body.replaceFirst("}$", (feature.body.equals("{}") ? "" : ",")
                + "\"companyId\":\"" + APPROVED_COMPANY + "\"}");
        mvc.perform(json(feature.url(account.bid()) + "?companyId=" + APPROVED_COMPANY, body)
                        .header("Authorization", account.token())
                        .header("X-Company-Id", APPROVED_COMPANY))
                .andExpect(status().isForbidden());
        assertNothingStarted(feature);
    }

    @ParameterizedTest
    @EnumSource
    void congTyKhacKhongXemDuocKetQua(Feature feature) throws Exception {
        stubAi(AiMode.MOCK, false);
        var location = runAndExpect(feature, "MOCK");
        aiAccess.remember(AiMode.API);
        mvc.perform(get(location).header("Authorization", register(newEmail()))).andExpect(status().isNotFound());
        mvc.perform(get(location).header("Authorization", account.token())).andExpect(status().isOk());
    }

    @Test
    void goiCuaCongTyKhacThiBao404TruocKhiXetQuyenAi() throws Exception {
        aiAccess.remember(AiMode.API);
        var stranger = register(newEmail());
        for (var feature : List.of(Feature.DRAFT, Feature.QUESTION, Feature.RISK_SCAN)) {
            mvc.perform(json(feature.url(account.bid()), feature.body).header("Authorization", stranger))
                    .andExpect(status().isNotFound());
        }
    }

    private void assertNothingStarted(Feature feature) throws Exception {
        mvc.perform(get(feature.url(account.bid())).header("Authorization", account.token()))
                .andExpect(jsonPath("$.data.length()").value(0));
        verifyNoInteractions(aiClient);
    }

    /** Bản nháp và quét rủi ro cần có yêu cầu đã trích trước. */
    private String runAndExpect(Feature feature, String aiMode) throws Exception {
        if (feature != Feature.EXTRACTION) {
            run(Feature.EXTRACTION, account);
        }
        var location = run(feature, account);
        mvc.perform(get(location).header("Authorization", account.token()))
                .andExpect(jsonPath("$.data.aiMode").value(aiMode));
        return location;
    }
}
