package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import vn.antova.common.persistence.AiMode;

/** Mỗi công ty có 50 lượt AI thật một ngày, tính chung cho cả bốn tính năng AI. */
class AiQuotaTest extends AiFeatureTestSupport {

    private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

    private Account account;

    /** Trích sẵn một lần, vì bản nháp và quét rủi ro cần có yêu cầu. */
    @BeforeEach
    void congTyDuocDuyetDaTrichYeuCau() throws Exception {
        account = approvedAccount(APPROVED_COMPANY);
        aiAccess.remember(AiMode.API);
        stubAi(AiMode.API, true);
        run(Feature.EXTRACTION, account);
        assertThat(used(APPROVED_COMPANY)).isEqualTo(1);
    }

    @ParameterizedTest
    @EnumSource
    void luot50ChayDuocLuot51BiChan(Feature feature) throws Exception {
        setUsed(49);
        run(feature, account);
        var before = count(feature);
        clearInvocations(aiClient);

        var tomorrow = LocalDate.now(VIETNAM).plusDays(1).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        call(feature, account).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.error.code").value("ai_quota_exceeded"))
                .andExpect(jsonPath("$.error.message").value("Công ty của bạn đã dùng hết 50 lượt AI hôm nay. "
                        + "Bạn dùng lại được từ 0 giờ ngày " + tomorrow + " (giờ Việt Nam)."));

        assertThat(count(feature)).isEqualTo(before);
        assertThat(used(APPROVED_COMPANY)).isEqualTo(50);
        verifyNoInteractions(aiClient);
    }

    @RepeatedTest(5)
    void conMotLuotMaHaiYeuCauCungLucThiChiMotDuocChay() throws Exception {
        setUsed(49);
        clearInvocations(aiClient);
        assertThat(callTogether(Feature.QUESTION, Feature.RISK_SCAN)).containsExactlyInAnyOrder(202, 429);
        waitUntilIdle();
        assertThat(mockingDetails(aiClient).getInvocations()).hasSize(1);
        assertThat(used(APPROVED_COMPANY)).isEqualTo(50);
    }

    @RepeatedTest(5)
    void haiLuotDauNgayCungLucThiTinhDuHai() throws Exception {
        jdbc.update("delete from ai_usage where company_id = cast(? as uuid)", APPROVED_COMPANY);
        assertThat(callTogether(Feature.QUESTION, Feature.RISK_SCAN)).containsExactly(202, 202);
        waitUntilIdle();
        assertThat(used(APPROVED_COMPANY)).isEqualTo(2);
    }

    @Test
    void luotCuaCongTyNayKhongTruCuaCongTyKhac() throws Exception {
        var other = approvedAccount(OTHER_APPROVED_COMPANY);
        setUsed(50);
        var location = run(Feature.EXTRACTION, other);
        assertThat(used(OTHER_APPROVED_COMPANY)).isEqualTo(1);
        assertThat(used(APPROVED_COMPANY)).isEqualTo(50);
        mvc.perform(get(location).header("Authorization", account.token())).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @EnumSource
    void cheDoMockThiKhongTinhVaKhongChan(Feature feature) throws Exception {
        setUsed(50);
        aiAccess.remember(AiMode.MOCK);
        stubAi(AiMode.MOCK, false);
        var location = run(feature, account);
        mvc.perform(get(location).header("Authorization", account.token()))
                .andExpect(jsonPath("$.data.aiMode").value("MOCK"));
        assertThat(used(APPROVED_COMPANY)).isEqualTo(50);
    }

    @Test
    void luotChayLoiVanTinh() throws Exception {
        when(aiClient.answer(anyString(), any(), anyList(), anyBoolean())).thenThrow(new IllegalStateException("lỗi"));
        var location = call(Feature.QUESTION, account).andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, account.token())).isEqualTo("FAILED");
        assertThat(used(APPROVED_COMPANY)).isEqualTo(2);
    }

    /** Chưa biết chế độ thì có thể là AI thật, nên vẫn tính lượt. */
    @Test
    void chuaBietCheDoThiVanTinhLuot() throws Exception {
        aiAccess.forget();
        run(Feature.QUESTION, account);
        assertThat(used(APPROVED_COMPANY)).isEqualTo(2);
    }

    @Test
    void yeuCauBiTuChoiVaBamLaiKhiDangChayThiKhongMatLuot() throws Exception {
        mvc.perform(json(account.bid() + "/drafts", "{\"kind\":\"KHONG_CO\"}")
                        .header("Authorization", account.token()))
                .andExpect(status().isBadRequest());
        jdbc.update("update extraction set status = 'PENDING', running = true, created_at = current_timestamp "
                + "where company_id = cast(? as uuid) and created_at = (select max(created_at) from extraction "
                + "where company_id = cast(? as uuid))", APPROVED_COMPANY, APPROVED_COMPANY);
        try {
            setUsed(50);
            call(Feature.EXTRACTION, account).andExpect(status().isAccepted());
            assertThat(used(APPROVED_COMPANY)).isEqualTo(50);
        } finally {
            jdbc.update("update extraction set status = 'DONE', running = null where company_id = cast(? as uuid)",
                    APPROVED_COMPANY);
        }
    }

    private List<Integer> callTogether(Feature... features) throws Exception {
        var gate = new CyclicBarrier(features.length);
        try (var pool = Executors.newFixedThreadPool(features.length)) {
            var calls = List.of(features).stream().map(feature -> (Callable<Integer>) () -> {
                gate.await();
                return call(feature, account).andReturn().getResponse().getStatus();
            }).toList();
            return pool.invokeAll(calls).stream().map(f -> f.resultNow()).toList();
        }
    }

    /** Chờ các lần chạy nền xong, để chúng không lẫn sang test sau. */
    private void waitUntilIdle() throws Exception {
        for (int i = 0; i < 100 && pending() > 0; i++) {
            Thread.sleep(50);
        }
        assertThat(pending()).isZero();
    }

    private int pending() {
        return jdbc.queryForObject("select (select count(*) from question where status = 'PENDING' and company_id = c.id)"
                + " + (select count(*) from risk_scan where status = 'PENDING' and company_id = c.id)"
                + " from company c where c.id = cast(? as uuid)", Integer.class, APPROVED_COMPANY);
    }

    private int count(Feature feature) {
        return jdbc.queryForObject("select count(*) from " + feature.name().toLowerCase()
                + " where company_id = cast(? as uuid)", Integer.class, APPROVED_COMPANY);
    }

    private void setUsed(int used) {
        jdbc.update("update ai_usage set used = ? where company_id = cast(? as uuid)", used, APPROVED_COMPANY);
    }

    private int used(String companyId) {
        return jdbc.queryForObject("select sum(used) from ai_usage where company_id = cast(? as uuid)",
                Integer.class, companyId);
    }
}
