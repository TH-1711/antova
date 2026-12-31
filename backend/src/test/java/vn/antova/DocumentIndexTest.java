package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;
import vn.antova.aihub.dto.PageData;
import vn.antova.aihub.entity.IndexStatus;
import vn.antova.aihub.entity.TenderDocument;
import vn.antova.aihub.repo.TenderDocumentRepo;
import vn.antova.common.ai.AiClient.IndexResult;
import vn.antova.common.ai.AiException;

/** Lập chỉ mục HSMT chạy nền sau khi nạp; lỗi ở đó không làm mất bản đã lưu. */
class DocumentIndexTest extends ApiTestSupport {

    private static final String DOCUMENT = TENDER + "/document";

    @Autowired
    TenderDocumentRepo documentRepo;

    @Autowired
    TransactionTemplate tx;

    @Test
    void lapChiMucXongThiCoSoDem() throws Exception {
        var token = register(newEmail());
        when(aiClient.indexDocument(any(), any(), anyList())).thenReturn(new IndexResult(317, 116));

        load(token).andExpect(jsonPath("$.data.indexStatus").value("PENDING"));

        assertThat(waitForIndex(token)).isEqualTo("DONE");
        mvc.perform(get(DOCUMENT).header("Authorization", token))
                .andExpect(jsonPath("$.data.clauseCount").value(317))
                .andExpect(jsonPath("$.data.linkCount").value(116))
                .andExpect(jsonPath("$.data.indexFailureReason").isEmpty());
        verify(aiClient).indexDocument(
                eq(ExplanationTest.companyOf(token)), eq(TENDER_ID), eq(List.of(new PageData(1, "Trang một"))));
    }

    @Test
    void aiLoiThiChiMucFailedNhungHsmtVanCon() throws Exception {
        var token = register(newEmail());
        when(aiClient.indexDocument(any(), any(), anyList()))
                .thenThrow(new AiException("Chưa kết nối được dịch vụ AI.", null))
                .thenReturn(new IndexResult(1, 0))
                .thenThrow(new IllegalStateException("lỗi lạ"));

        load(token);
        assertThat(waitForIndex(token)).isEqualTo("FAILED");
        mvc.perform(get(DOCUMENT).header("Authorization", token))
                .andExpect(jsonPath("$.data.indexFailureReason").value("Chưa kết nối được dịch vụ AI."));
        mvc.perform(get(DOCUMENT + "/pages/1").header("Authorization", token))
                .andExpect(jsonPath("$.data.text").value("Trang một"));

        load(token).andExpect(jsonPath("$.data.indexStatus").value("PENDING"));
        assertThat(waitForIndex(token)).isEqualTo("DONE");
        assertThat(stored(token).getIndexFailureReason()).isNull();

        load(token).andExpect(jsonPath("$.data.clauseCount").isEmpty());
        assertThat(waitForIndex(token)).isEqualTo("FAILED");
        assertThat(stored(token).getIndexFailureReason()).isNotBlank();
    }

    @Test
    void jobCuaBanCuXongSauKhongDeLenBanMoi() throws Exception {
        var token = register(newEmail());
        var oldStarted = new CountDownLatch(1);
        var releaseOld = new CountDownLatch(1);
        var oldJob = new AtomicReference<Thread>();
        when(aiClient.indexDocument(any(), any(), anyList())).thenAnswer(call -> {
            List<PageData> pages = call.getArgument(2);
            if (!pages.getFirst().text().equals("Bản cũ")) {
                return new IndexResult(9, 4);
            }
            oldJob.set(Thread.currentThread());
            oldStarted.countDown();
            releaseOld.await(5, TimeUnit.SECONDS);
            return new IndexResult(1, 1);
        });

        load(token, "Bản cũ");
        assertThat(oldStarted.await(5, TimeUnit.SECONDS)).isTrue();
        load(token, "Bản mới");
        assertThat(waitForIndex(token)).isEqualTo("DONE");
        releaseOld.countDown();
        assertThat(oldJob.get().join(Duration.ofSeconds(5))).isTrue();

        assertThat(stored(token).getIndexStatus()).isEqualTo(IndexStatus.DONE);
        assertThat(stored(token).getClauseCount()).isEqualTo(9);
        assertThat(stored(token).getLinkCount()).isEqualTo(4);
    }

    @ParameterizedTest
    @CsvSource(value = {"null,1", "1,null", "-1,1", "1,-1"}, nullValues = "null")
    void soDemThieuHoacAmThiFailed(Integer clauses, Integer links) throws Exception {
        var token = register(newEmail());
        when(aiClient.indexDocument(any(), any(), anyList())).thenReturn(new IndexResult(clauses, links));

        load(token);

        assertThat(waitForIndex(token)).isEqualTo("FAILED");
        mvc.perform(get(DOCUMENT).header("Authorization", token))
                .andExpect(jsonPath("$.data.indexFailureReason").value("Dịch vụ AI trả số liệu chỉ mục không hợp lệ."))
                .andExpect(jsonPath("$.data.clauseCount").isEmpty());
    }

    @Test
    void choQuaLauThiBaoFailed() throws Exception {
        var token = register(newEmail());
        var document = new TenderDocument(ExplanationTest.companyOf(token), TENDER_ID);
        document.replace("Trang một", 1, Instant.now().minus(Duration.ofMinutes(6)));
        tx.executeWithoutResult(s -> documentRepo.save(document));

        mvc.perform(get(DOCUMENT).header("Authorization", token))
                .andExpect(jsonPath("$.data.indexStatus").value("FAILED"))
                .andExpect(jsonPath("$.data.indexFailureReason")
                        .value("Lập chỉ mục HSMT bị gián đoạn. Nạp lại HSMT để lập lại."));
    }

    private ResultActions load(String token) throws Exception {
        return load(token, "Trang một");
    }

    private ResultActions load(String token, String page) throws Exception {
        var body = "{\"content\":\"" + page + "\"}";
        return mvc.perform(json(put(DOCUMENT), body).header("Authorization", token))
                .andExpect(status().isOk());
    }

    private String waitForIndex(String token) throws Exception {
        for (int i = 0; i < 100; i++) {
            var body = mvc.perform(get(DOCUMENT).header("Authorization", token))
                    .andReturn().getResponse().getContentAsString();
            String state = JsonPath.read(body, "$.data.indexStatus");
            if (!state.equals("PENDING")) {
                return state;
            }
            Thread.sleep(50);
        }
        return "PENDING";
    }

    private TenderDocument stored(String token) {
        UUID company = ExplanationTest.companyOf(token);
        return tx.execute(s -> documentRepo.findByCompanyIdAndTenderId(company, TENDER_ID).orElseThrow());
    }
}
