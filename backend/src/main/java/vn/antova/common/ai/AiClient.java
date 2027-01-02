package vn.antova.common.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import vn.antova.common.persistence.AiMode;

/**
 * Cửa duy nhất gọi sang FastAPI. Lệnh gọi có thể mất hàng chục giây, nên chỉ controller và job được dùng:
 * hai lớp này không mở transaction. Service, logic và repo không được dùng.
 * Tham số kiểu Object là DTO của module, vì common không được biết module nào. JSON của chúng phải khớp
 * ai-service/app/shared.py, và được kiểm tra bằng test hợp đồng trong ai-service/tests.
 */
@Component
public class AiClient {

    private static final int MAX_REASON = 300;

    /** group: nhóm của yêu cầu, để biết agent nào lo. Chỉ có với HSMT dài. */
    public record ExtractedRequirement(
            String name, String condition, int page, String quote, String severity,
            String metric, String op, BigDecimal value, String unit, String group,
            Boolean guardPassed, String guardReason) {

        /** Yêu cầu đạt cổng, không có ngưỡng. */
        public ExtractedRequirement(String name, String condition, int page, String quote, String severity) {
            this(name, condition, page, quote, severity, null, null, null, null);
        }

        /** Yêu cầu đạt cổng, chưa có nhóm. */
        public ExtractedRequirement(
                String name, String condition, int page, String quote, String severity,
                String metric, String op, BigDecimal value, String unit) {
            this(name, condition, page, quote, severity, metric, op, value, unit, null, true, null);
        }
    }

    /** Câu trượt cổng chống bịa hoặc đọc từ trang scan: chỉ có tên, trang, câu trích và lý do. */
    public record Unproven(String name, int page, String quote, String reason) {}

    /** Hợp đồng SCORE dùng snake_case, giống frontend đang đọc. */
    public record ScoreRow(
            @JsonProperty("requirement_id") String requirementId, String status, String severity, String reason,
            int page, @JsonProperty("missing_docs") List<String> missingDocs) {}

    public record ScoreResult(
            @JsonProperty("dossier_id") String dossierId, List<ScoreRow> results, String conclusion) {}

    public record TurnProposal(String field, BigDecimal value, String unit) {}

    public record TurnAsked(String requirementId, String field) {}

    public record ScoreTurnResult(AiMode mode, String reply, TurnProposal proposal, TurnAsked asked) {}

    public record Source(int page, String quote) {}

    public record FoundWarning(
            String title, String detail, String severity, String lossCaseId, int page, String quote,
            JsonNode explanation) {

        public String explanationJson() {
            return objectText(explanation);
        }
    }

    public record ExtractResult(AiMode mode, List<ExtractedRequirement> requirements, List<Unproven> needsReview) {

        public ExtractResult {
            needsReview = needsReview == null ? List.of() : needsReview;
        }

        public ExtractResult(AiMode mode, List<ExtractedRequirement> requirements) {
            this(mode, requirements, List.of());
        }
    }

    public record DraftResult(AiMode mode, String content, List<Source> citations) {}

    public record WorkItem(String text, boolean done, Integer page) {}

    public record WorkQuestion(String question, Integer page) {}

    public record WorkProposal(String departmentCode, String title, String detail) {}

    public record WorkResult(
            AiMode mode, String content, List<WorkItem> checklist, List<Source> citations,
            List<WorkQuestion> missing, List<WorkProposal> proposals, List<String> notes) {}

    public record ConsultQuote(String documentId, String quote) {}

    public record ConsultResult(AiMode mode, boolean found, String answer, List<ConsultQuote> citations) {}

    /** caseIds là các ca trượt câu trả lời dựa vào; dịch vụ AI bản cũ không trả trường này. */
    public record AnswerResult(
            AiMode mode, boolean found, String answer, List<Source> citations, List<String> caseIds,
            JsonNode explanation) {

        public AnswerResult {
            caseIds = caseIds == null ? List.of() : caseIds;
        }

        public String explanationJson() {
            return objectText(explanation);
        }
    }

    public record RiskResult(AiMode mode, List<FoundWarning> warnings) {}

    /** Chỉ giữ các số backend lưu lại, phần còn lại của response bỏ qua. */
    public record IndexResult(Integer clauses, Integer links) {}

    public record ChangedPage(int page, String text) {}

    public record ChangedPart(String label, int page, String status) {}

    /** keptPages theo thứ tự quotes đã gửi: số trang mới, hoặc null khi phần đó đã đổi. */
    public record DiffResult(List<ChangedPart> changes, List<ChangedPage> changedPages, List<Integer> keptPages) {}

    /** topic là một giá trị của SignalTopic bên module forecast. */
    public record ReasonSignal(String topic, String quote) {}

    public record ReasonResult(AiMode mode, List<ReasonSignal> signals) {}

    private record ErrorBody(Object detail) {}

    /** Chữ của một trang PDF. scanned là trang đọc bằng nhận dạng chữ. */
    public record PdfText(int page, String text, boolean scanned) {}

    public record PdfUnread(int page) {}

    public record PdfPages(List<PdfText> pages, List<PdfUnread> unreadPages) {}

    public record ProposedFact(
            String field, String name, BigDecimal value, String unit, int page, String quote, boolean scanned) {}

    public record FactsResult(AiMode mode, List<ProposedFact> facts, int dropped) {}

    /** label và quote trống khi câu trích AI đưa ra không có trong bài. */
    public record NewsItem(
            String title, String url, Instant publishedAt, String mention, String label, String quote) {}

    /** since và until là khoảng ngày của các bài đã đọc, trống khi không có bài nào. */
    public record NewsResult(AiMode mode, List<NewsItem> items, int scanned, Instant since, Instant until) {}

    private final RestClient http;

    public AiClient(@Value("${antova.ai.base-url}") String baseUrl) {
        // HTTP/1.1: Uvicorn không hỗ trợ nâng cấp lên HTTP/2.
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2))
                .build());
        factory.setReadTimeout(Duration.ofSeconds(60));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public ExtractResult extractRequirements(String tenderCode, List<?> pages) {
        return post("/v1/requirement-extractions", Map.of("tenderCode", tenderCode, "pages", pages),
                ExtractResult.class);
    }

    /** pages chỉ là các mục đã đổi của bản HSMT sửa đổi. */
    public ExtractResult extractChanged(String tenderCode, List<?> pages) {
        return post("/v1/requirement-extractions",
                Map.of("tenderCode", tenderCode, "pages", pages, "partial", true), ExtractResult.class);
    }

    public DiffResult diffDocument(List<?> before, List<?> after, List<String> quotes) {
        return post("/v1/document-diffs", Map.of("before", before, "after", after, "quotes", quotes),
                DiffResult.class);
    }

    public DraftResult writeDraft(String kind, Object context, List<?> lossCases) {
        return post("/v1/drafts", Map.of("kind", kind, "context", context, "lossCases", lossCases), DraftResult.class);
    }

    public WorkResult workPackage(Object input) {
        return send(http.post().uri("/v1/work-packages").body(input), WorkResult.class);
    }

    public ConsultResult consult(Object input) {
        return send(http.post().uri("/v1/consultations").body(input), ConsultResult.class);
    }

    public AnswerResult answer(
            UUID companyId, UUID tenderId, String question, Object context, List<?> pages, List<?> lossCases) {
        return post("/v1/answers",
                Map.of("companyId", companyId, "tenderId", tenderId,
                        "question", question, "context", context, "pages", pages, "lossCases", lossCases),
                AnswerResult.class);
    }

    public IndexResult indexDocument(UUID companyId, UUID tenderId, List<?> pages) {
        return post("/v1/document-indexes",
                Map.of("companyId", companyId, "tenderId", tenderId, "pages", pages), IndexResult.class);
    }

    public RiskResult scanRisks(Object context, List<?> drafts, List<?> lossCases) {
        return post("/v1/risk-scans", Map.of("context", context, "drafts", drafts, "lossCases", lossCases),
                RiskResult.class);
    }

    public ScoreResult score(String dossierId, List<?> requirements, List<?> facts) {
        return post("/v1/score", Map.of("dossierId", dossierId, "requirements", requirements, "facts", facts),
                ScoreResult.class);
    }

    /** Ba lệnh của lượt agent trả ngay, agent chạy nền bên ai-service. Kiểu trả về là DTO của module. Lỗi: AgentRunError. */
    public <T> T startAgentRun(Object run, Class<T> type) {
        return agentRun(() -> http.post().uri("/v1/agent-runs").body(run).retrieve().body(type));
    }

    public <T> T getAgentRun(UUID runId, UUID companyId, Class<T> type) {
        var uri = "/v1/agent-runs/{id}?companyId={company}";
        return agentRun(() -> http.get().uri(uri, runId, companyId).retrieve().body(type));
    }

    public <T> T getAgentEvents(UUID runId, UUID companyId, long after, Class<T> type) {
        var uri = "/v1/agent-runs/{id}/events?companyId={company}&after={after}";
        return agentRun(() -> http.get().uri(uri, runId, companyId, after).retrieve().body(type));
    }

    public <T> T replyAgentRun(UUID runId, UUID companyId, String agent, Object reply, Class<T> type) {
        var uri = "/v1/agent-runs/{id}/tasks/{agent}/replies?companyId={company}";
        return agentRun(() -> http.post().uri(uri, runId, agent, companyId).body(reply).retrieve().body(type));
    }

    private <T> T agentRun(Supplier<T> call) {
        try {
            return Objects.requireNonNull(call.get(), "Dịch vụ AI trả về nội dung rỗng.");
        } catch (RestClientResponseException e) {
            var known = AgentRunError.of(e);
            throw known != null ? known : new AiException(reasonOf(e).orElse("Dịch vụ AI đang gặp lỗi."), e);
        } catch (ResourceAccessException e) {
            throw new AiException("Chưa kết nối được dịch vụ AI, hoặc dịch vụ trả lời quá lâu.", e);
        }
    }

    public ScoreTurnResult scoreTurn(Object score, List<?> details, List<?> history, String message) {
        return post("/v1/score-turns",
                Map.of("score", score, "details", details, "history", history, "message", message),
                ScoreTurnResult.class);
    }

    /** Đọc chữ theo trang, gồm cả trang scan. Không gọi mô hình. */
    public PdfPages readPdf(byte[] content) {
        return send(http.post().uri("/v1/documents/pages").contentType(MediaType.APPLICATION_PDF).body(content),
                PdfPages.class);
    }

    /** Chỉ số đề xuất từ một giấy tờ công ty. Người dùng duyệt rồi mới lưu. */
    public FactsResult extractFacts(List<PdfText> pages) {
        return post("/v1/company-facts", Map.of("pages", pages), FactsResult.class);
    }

    /** Tin báo chí nhắc tới chủ đầu tư hoặc cùng tỉnh. Chỉ gửi hai thông tin công khai của gói. */
    public NewsResult findNews(String investor, String province) {
        return post("/v1/investor-news", Map.of("investor", investor, "province", province), NewsResult.class);
    }

    public ReasonResult readReason(String reason, Object tender) {
        return post("/v1/reason-readings", Map.of("reason", reason, "tender", tender), ReasonResult.class);
    }

    private <T> T post(String path, Map<String, Object> body, Class<T> type) {
        return send(http.post().uri(path).body(body), type);
    }

    private <T> T send(RestClient.RequestHeadersSpec<?> request, Class<T> type) {
        try {
            var result = request.retrieve().body(type);
            if (result == null) {
                throw new IllegalStateException("Dịch vụ AI trả về nội dung rỗng.");
            }
            return result;
        } catch (RestClientResponseException e) {
            var reason = reasonOf(e);
            throw new AiException(reason.orElse("Dịch vụ AI đang gặp lỗi."), e,
                    isTemporary(e.getStatusCode().value(), reason.isPresent()));
        } catch (ResourceAccessException e) {
            throw new AiException("Chưa kết nối được dịch vụ AI, hoặc dịch vụ trả lời quá lâu.", e, true);
        }
    }

    /**
     * ai-service trả 502 kèm lời báo cho lỗi nội dung (kết quả sai mẫu, câu trích bịa), chạy lại chỉ tốn tiền.
     * 502 không kèm lời báo là của proxy đứng trước.
     */
    private static boolean isTemporary(int status, boolean named) {
        return status == 503 || status == 504 || (status == 502 && !named);
    }

    /** Phần giải thích giữ nguyên dạng chữ JSON, không đọc bên trong. Thiếu hoặc null thì trống. */
    private static String objectText(JsonNode node) {
        return node == null || node.isNull() ? null : node.toString();
    }

    /** Lỗi có tên của FastAPI có detail là chuỗi. Lỗi 422 tự sinh có detail là danh sách, không đưa ra ngoài. */
    private static Optional<String> reasonOf(RestClientResponseException e) {
        if (e.getStatusCode().value() == 404) {
            // Sai địa chỉ, proxy hay dịch vụ bản cũ đều ra 404. Lời báo mặc định là tiếng Anh, không đưa ra ngoài.
            return Optional.of("Dịch vụ AI không tìm thấy lệnh này: địa chỉ dịch vụ AI sai, hoặc dịch vụ AI cũ hơn backend.");
        }
        try {
            var body = e.getResponseBodyAs(ErrorBody.class);
            if (body != null && body.detail() instanceof String detail && detail.length() <= MAX_REASON) {
                return Optional.of(detail);
            }
        } catch (RestClientException | IllegalStateException unreadable) {
            e.addSuppressed(unreadable);
        }
        return Optional.empty();
    }
}
