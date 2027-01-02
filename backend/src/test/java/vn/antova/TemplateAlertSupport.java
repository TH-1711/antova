package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;
import java.util.function.Function;
import org.mockito.ArgumentCaptor;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.ScoreResult;
import vn.antova.common.ai.AiClient.ScoreRow;
import vn.antova.common.persistence.AiMode;

/** Trích, xác nhận yêu cầu, giả lập core chấm và đọc lại những gì backend đã gửi cho core. */
abstract class TemplateAlertSupport extends TemplateTestSupport {

    static final JsonMapper JSON = JsonMapper.builder().build();

    /** Yêu cầu có ngưỡng ">= value VND". metric hoặc group để null khi AI không gán. */
    static ExtractedRequirement requirement(int page, String metric, String value, String group) {
        var amount = value == null ? null : new BigDecimal(value);
        return new ExtractedRequirement(
                "Yêu cầu " + page, ">= " + value + " VND", page, "Câu trích " + page, "Gây loại",
                metric, metric == null ? null : ">=", amount, value == null ? null : "VND", group, true, null);
    }

    static ExtractedRequirement similar(int page) {
        return requirement(page, SIMILAR, "900000000", "kinh_nghiem");
    }

    /** Trích xong các yêu cầu cho gói thầu mẫu, trả Location của lần trích. Chưa câu nào được xác nhận. */
    String extract(String token, ExtractedRequirement... found) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList()))
                .thenReturn(new ExtractResult(AiMode.MOCK, List.of(found)));
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        return location;
    }

    String requirementId(String location, int page, String token) throws Exception {
        List<String> ids = read(fetch(location, token), "$.data.requirements[?(@.page == " + page + ")].id");
        assertThat(ids).hasSize(1);
        return ids.getFirst();
    }

    ResultActions reviewRequirement(String id, String body, String token) throws Exception {
        return mvc.perform(json(patch("/api/v1/requirements/" + id), body).header("Authorization", token));
    }

    void confirmPages(String token, String location, int... pages) throws Exception {
        for (var page : pages) {
            var id = requirementId(location, page, token);
            reviewRequirement(id, "{\"confirmed\":true}", token).andExpect(status().isOk());
        }
    }

    /** Trích rồi xác nhận hết. */
    void confirmed(String token, ExtractedRequirement... found) throws Exception {
        var location = extract(token, found);
        confirmPages(token, location, List.of(found).stream().mapToInt(ExtractedRequirement::page).toArray());
    }

    String bidOf(String token) throws Exception {
        var created = mvc.perform(post(TENDER + "/bids").header("Authorization", token));
        return read(created.andExpect(status().isCreated()), "$.data.id");
    }

    ResultActions alerts(String token, String bid) throws Exception {
        return fetch("/api/v1/dossiers/" + bid + "/alerts", token);
    }

    /** Core giả: trả một dòng cho mỗi phần tử nhận được, đúng ID đã gửi, trạng thái do statusOf quyết định. */
    void stubScore(Function<JsonNode, String> statusOf) {
        doAnswer(call -> {
            String dossier = call.getArgument(0);
            List<?> sent = call.getArgument(1);
            var rows = sent.stream().map(item -> row(JSON.valueToTree(item), statusOf)).toList();
            return new ScoreResult(dossier, rows, "can_bo_sung");
        }).when(aiClient).score(anyString(), anyList(), anyList());
    }

    private static ScoreRow row(JsonNode sent, Function<JsonNode, String> statusOf) {
        var result = statusOf.apply(sent);
        var severity = switch (result) {
            case "khong_dat" -> "gay_loai";
            case "chua_ro" -> "can_doc_lai";
            default -> null;
        };
        var page = sent.get("page").asInt();
        return new ScoreRow(sent.get("id").asString(), result, severity, "Lý do " + page, page, List.of());
    }

    /** Mọi phần tử requirements đã gửi cho core, đúng dạng JSON. */
    List<JsonNode> sentToCore() {
        ArgumentCaptor<List<Object>> sent = requirementsCaptor();
        verify(aiClient, atLeastOnce()).score(eq(TENDER_ID.toString()), sent.capture(), anyList());
        return trees(sent);
    }

    List<JsonNode> factsSentToCore() {
        ArgumentCaptor<List<Object>> sent = requirementsCaptor();
        verify(aiClient, atLeastOnce()).score(eq(TENDER_ID.toString()), anyList(), sent.capture());
        return trees(sent);
    }

    void coreNotCalled() {
        verify(aiClient, never()).score(anyString(), anyList(), anyList());
    }

    static List<JsonNode> trees(ArgumentCaptor<List<Object>> captured) {
        return captured.getAllValues().stream()
                .flatMap(List::stream)
                .map(item -> (JsonNode) JSON.valueToTree(item))
                .toList();
    }

    @SuppressWarnings("unchecked")
    static ArgumentCaptor<List<Object>> requirementsCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }

    /** Ô chữ của một phần tử JSON; vắng và null như nhau. */
    static String text(JsonNode node, String field) {
        var value = node.get(field);
        return value == null || value.isNull() ? null : value.asString();
    }

    static BigDecimal number(JsonNode node, String field) {
        var value = node.get(field);
        return value == null || value.isNull() ? null : value.decimalValue();
    }
}
