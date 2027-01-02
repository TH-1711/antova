package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.ScoreResult;
import vn.antova.common.ai.AiClient.ScoreRow;

/** Duyệt cùng lúc, gọi core theo lô, core trả thiếu hoặc lạ, và câu trượt cổng. */
class TemplateReviewEdgeTest extends TemplateAlertSupport {

    private static final int AT_ONCE = 6;

    @Test
    void duyetNhieuMauCungLucThiDeuThanhCongVaMoiBanThemDungMotMau() throws Exception {
        var token = register(newEmail());
        var ids = new ArrayList<String>();
        for (var i = 0; i < AT_ONCE; i++) {
            ids.add(metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu " + i, REVENUE, ">="));
        }

        var codes = together(ids.stream().<Callable<Integer>>map(id -> () -> approval(token, id)).toList());

        // Các lượt duyệt của một công ty chạy lần lượt: không lượt nào phải bấm lại.
        assertThat(codes).hasSize(AT_ONCE).containsOnly(200);
        List<String> published = read(pack(token, SOFTWARE), "$.data.checks[*].templateId");
        assertThat(published).containsExactlyInAnyOrderElementsOf(ids);
        pack(token, SOFTWARE).andExpect(jsonPath("$.data.version").value(AT_ONCE));
        for (var version = 1; version <= AT_ONCE; version++) {
            pack(token, SOFTWARE, version).andExpect(jsonPath("$.data.checks.length()").value(version));
        }
        fetch(TEMPLATES + "?status=DRAFT", token).andExpect(jsonPath("$.meta.total").value(0));
    }

    @Test
    void bamDuyetMotMauHaiLanCungLucChiRaMotBan() throws Exception {
        var token = register(newEmail());
        var id = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", REVENUE, ">=");

        var codes = together(List.of(() -> approval(token, id), () -> approval(token, id)));

        assertThat(codes).containsExactly(200, 200);
        pack(token, SOFTWARE).andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    void coreThieuDongHoacTraTrangThaiLaThiLaChuaRo() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, ">="));
        confirmed(token, similar(1), similar(2));
        var bid = bidOf(token);
        doAnswer(call -> {
            List<?> sent = call.getArgument(1);
            var id = JSON.valueToTree(sent.getFirst()).get("id").asString();
            var odd = new ScoreRow(id, "khong_biet", null, "Lạ", 1, List.of());
            return new ScoreResult(call.getArgument(0), List.of(odd), "can_bo_sung");
        }).when(aiClient).score(anyString(), anyList(), anyList());

        alerts(token, bid)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alerts[0].status").value("chua_ro"))
                .andExpect(jsonPath("$.data.alerts[0].requirements.length()").value(2))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].status").value("chua_ro"))
                .andExpect(jsonPath("$.data.alerts[0].requirements[1].status").value("chua_ro"))
                .andExpect(jsonPath("$.data.alerts[0].requirements[1].reason").isNotEmpty());
    }

    @Test
    void quaNamTramPhepSoThiGuiTheoLoVaKhongRoiCauNao() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Sàn", SIMILAR, ">="));
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Trần", SIMILAR, "<="));
        confirmed(token, IntStream.rangeClosed(1, 251)
                .mapToObj(TemplateAlertSupport::similar)
                .toArray(ExtractedRequirement[]::new));
        var bid = bidOf(token);
        stubScore(sent -> "khong_dat");

        alerts(token, bid)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.alerts.length()").value(2))
                .andExpect(jsonPath("$.data.alerts[0].requirements.length()").value(251))
                .andExpect(jsonPath("$.data.alerts[1].requirements.length()").value(251));

        var captor = requirementsCaptor();
        verify(aiClient, times(2)).score(anyString(), captor.capture(), anyList());
        assertThat(captor.getAllValues()).extracting(List::size).containsExactly(500, 2);
        assertThat(trees(captor)).extracting(n -> text(n, "id")).doesNotHaveDuplicates().hasSize(502);
    }

    @Test
    void cauTruotCongDuocDemLaChuaXacNhanVaKhongGuiCore() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, ">="));
        var failed = new ExtractedRequirement("Yêu cầu 2", ">= 1", 2, "Câu trích 2", "Gây loại",
                SIMILAR, ">=", null, "VND", "kinh_nghiem", false, "Không thấy câu trích");
        var location = extract(token, similar(1), failed);
        confirmPages(token, location, 1);
        var doubtful = requirementId(location, 2, token);
        var bid = bidOf(token);
        stubScore(sent -> "chua_ro");

        reviewRequirement(doubtful, "{\"confirmed\":true}", token).andExpect(status().isConflict());
        alerts(token, bid)
                .andExpect(jsonPath("$.data.unconfirmed").value(1))
                .andExpect(jsonPath("$.data.alerts[0].requirements.length()").value(1));
        assertThat(sentToCore()).extracting(n -> n.get("page").asInt()).containsExactly(1);
    }

    private int approval(String token, String id) throws Exception {
        return decide(token, id, "{\"approved\":true}").andReturn().getResponse().getStatus();
    }

    /** Thả mọi lệnh cùng một lúc, trả kết quả theo thứ tự đưa vào. */
    private static List<Integer> together(List<Callable<Integer>> calls) throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(calls.size())) {
            var running = calls.stream()
                    .map(call -> pool.submit(() -> {
                        start.await();
                        return call.call();
                    }))
                    .toList();
            start.countDown();
            var results = new ArrayList<Integer>();
            for (var future : running) {
                results.add(future.get());
            }
            return results;
        }
    }
}
