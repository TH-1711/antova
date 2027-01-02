package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.JsonNode;
import vn.antova.common.ai.AiClient.AnswerResult;
import vn.antova.common.ai.AiClient.DraftResult;
import vn.antova.common.ai.AiClient.RiskResult;
import vn.antova.common.ai.AiClient.Source;
import vn.antova.common.persistence.AiMode;

/** AI Hub (soạn nháp, TovaBot) nhận điểm kiểm của bản gói mới nhất qua lesson của ca trượt gốc. */
class TemplateLessonTest extends TemplateAlertSupport {

    private static final String SOFTWARE_NOTE = "\nĐiểm kiểm đã duyệt (gói Phần mềm bản %d): %s";

    @Test
    void banNhapNhanDiemKiemCuaBanMoiNhatTheoThuTuDuyet() throws Exception {
        var token = register(newEmail());
        var source = ownCase(token, "Ca có mẫu", SOFTWARE);
        var plain = ownCase(token, "Ca không mẫu", SOFTWARE);
        var first = metricTemplate(token, source, "Đủ hợp đồng", SIMILAR, ">=");
        var second = groupTemplate(token, source, "Đủ nhân sự", "nhan_su");
        var bid = draftableBid(token);
        assertThat(draftLessons(token, bid)).containsEntry(source, LESSON);

        approve(token, first);
        assertThat(draftLessons(token, bid))
                .containsEntry(source, LESSON + SOFTWARE_NOTE.formatted(1, "Đủ hợp đồng"));

        approve(token, second);
        assertThat(draftLessons(token, bid))
                .containsEntry(source, LESSON + SOFTWARE_NOTE.formatted(2, "Đủ hợp đồng; Đủ nhân sự"))
                .containsEntry(plain, LESSON);

        reject(token, first);
        assertThat(draftLessons(token, bid))
                .containsEntry(source, LESSON + SOFTWARE_NOTE.formatted(3, "Đủ nhân sự"));

        reject(token, second);
        assertThat(draftLessons(token, bid)).containsEntry(source, LESSON);
    }

    @Test
    void caDungChungLinhVucKhacNhanDiemKiemCuaLinhVucCuaCa() throws Exception {
        var token = register(newEmail());
        var bid = draftableBid(token);
        var original = draftLessons(token, bid);
        approve(token, metricTemplate(token, SHARED_HARDWARE_CASE, "Hiệu lực bảo lãnh", REVENUE, ">="));

        assertThat(draftLessons(token, bid))
                .containsEntry(SHARED_HARDWARE_CASE, original.get(SHARED_HARDWARE_CASE)
                        + "\nĐiểm kiểm đã duyệt (gói Thiết bị bản 1): Hiệu lực bảo lãnh")
                .containsEntry(SHARED_SOFTWARE_CASE, original.get(SHARED_SOFTWARE_CASE));
    }

    @Test
    void congTyKhacKhongNhanDiemKiemCuaMinh() throws Exception {
        var owner = register(newEmail());
        approve(owner, metricTemplate(owner, SHARED_SOFTWARE_CASE, "Bí quyết của A", REVENUE, ">="));
        var stranger = register(newEmail());

        var lessons = draftLessons(stranger, draftableBid(stranger));

        assertThat(lessons).containsKey(SHARED_SOFTWARE_CASE);
        assertThat(lessons.values()).noneMatch(l -> l.contains("Bí quyết của A") || l.contains("Điểm kiểm"));
    }

    @Test
    void tovaBotCungNhanDiemKiemMoiNhat() throws Exception {
        var token = register(newEmail());
        var source = ownCase(token, "Ca có mẫu", SOFTWARE);
        approve(token, metricTemplate(token, source, "Đủ hợp đồng", SIMILAR, ">="));
        var bid = draftableBid(token);
        when(aiClient.answer(any(), any(), anyString(), any(), anyList(), anyList())).thenReturn(
                new AnswerResult(AiMode.MOCK, false, "Không rõ", List.of(), List.of(), null));

        var asked = json("/api/v1/bids/" + bid + "/questions", "{\"text\":\"Cần lưu ý gì?\"}");
        var location = mvc.perform(asked.header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");

        ArgumentCaptor<List<Object>> sent = requirementsCaptor();
        verify(aiClient).answer(any(), any(), anyString(), any(), anyList(), sent.capture());
        assertThat(lessonsById(trees(sent)))
                .containsEntry(source, LESSON + SOFTWARE_NOTE.formatted(1, "Đủ hợp đồng"));
    }

    @Test
    void quetRuiRoVaKhoCaVanGiuBaiHocGoc() throws Exception {
        var token = register(newEmail());
        var source = ownCase(token, "Ca có mẫu", SOFTWARE);
        approve(token, metricTemplate(token, source, "Đủ hợp đồng", SIMILAR, ">="));
        var bid = draftableBid(token);
        when(aiClient.scanRisks(any(), anyList(), anyList()))
                .thenReturn(new RiskResult(AiMode.MOCK, List.of()));

        var location = mvc.perform(post("/api/v1/bids/" + bid + "/risk-scans").header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");

        ArgumentCaptor<List<Object>> sent = requirementsCaptor();
        verify(aiClient).scanRisks(any(), anyList(), sent.capture());
        assertThat(lessonsById(trees(sent))).containsEntry(source, LESSON);
        List<String> listed = read(fetch(LOSS_CASES, token), "$.data[?(@.id == '" + source + "')].lesson");
        assertThat(listed).containsExactly(LESSON);
    }

    /** Gói đang dự thầu đã trích yêu cầu, đủ để soạn nháp, hỏi đáp và quét. */
    private String draftableBid(String token) throws Exception {
        extract(token, similar(1));
        return bidOf(token);
    }

    /** Soạn một mục rồi trả lesson theo ID ca, đúng như đã gửi cho AI. */
    private Map<String, String> draftLessons(String token, String bid) throws Exception {
        clearInvocations(aiClient);
        when(aiClient.writeDraft(anyString(), any(), anyList()))
                .thenReturn(new DraftResult(AiMode.MOCK, "Nội dung nháp", List.of(new Source(1, "Câu trích 1"))));
        var request = json("/api/v1/bids/" + bid + "/drafts", "{\"kind\":\"COVER_LETTER\"}");
        var location = mvc.perform(request.header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        ArgumentCaptor<List<Object>> sent = requirementsCaptor();
        verify(aiClient).writeDraft(eq("COVER_LETTER"), any(), sent.capture());
        return lessonsById(trees(sent));
    }

    private static Map<String, String> lessonsById(List<JsonNode> cases) {
        return cases.stream().collect(Collectors.toMap(c -> text(c, "id"), c -> text(c, "lesson")));
    }
}
