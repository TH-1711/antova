package vn.antova.common.ai;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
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

    public record ExtractedRequirement(
            String name, String condition, int page, String quote, String severity,
            String metric, String op, BigDecimal value, String unit) {

        /** HSMT ngắn: chưa đọc được ngưỡng. */
        public ExtractedRequirement(String name, String condition, int page, String quote, String severity) {
            this(name, condition, page, quote, severity, null, null, null, null);
        }
    }

    /** Hợp đồng SCORE dùng snake_case, giống frontend đang đọc. */
    public record ScoreRow(
            @JsonProperty("requirement_id") String requirementId, String status, String severity, String reason,
            int page, @JsonProperty("missing_docs") List<String> missingDocs) {}

    public record ScoreResult(
            @JsonProperty("dossier_id") String dossierId, List<ScoreRow> results, String conclusion) {}

    public record Source(int page, String quote) {}

    public record FoundWarning(
            String title, String detail, String severity, String lossCaseId, int page, String quote) {}

    public record ExtractResult(AiMode mode, List<ExtractedRequirement> requirements) {}

    public record DraftResult(AiMode mode, String content, List<Source> citations) {}

    public record AnswerResult(AiMode mode, boolean found, String answer, List<Source> citations) {}

    public record RiskResult(AiMode mode, List<FoundWarning> warnings) {}

    private record ErrorBody(Object detail) {}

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

    public DraftResult writeDraft(String kind, Object context) {
        return post("/v1/drafts", Map.of("kind", kind, "context", context), DraftResult.class);
    }

    public AnswerResult answer(String question, Object context, List<?> pages) {
        return post("/v1/answers", Map.of("question", question, "context", context, "pages", pages),
                AnswerResult.class);
    }

    public RiskResult scanRisks(Object context, List<?> drafts, List<?> lossCases) {
        return post("/v1/risk-scans", Map.of("context", context, "drafts", drafts, "lossCases", lossCases),
                RiskResult.class);
    }

    public ScoreResult score(String dossierId, List<?> requirements, List<?> facts) {
        return post("/v1/score", Map.of("dossierId", dossierId, "requirements", requirements, "facts", facts),
                ScoreResult.class);
    }

    private <T> T post(String path, Map<String, Object> body, Class<T> type) {
        try {
            var result = http.post().uri(path).body(body).retrieve().body(type);
            if (result == null) {
                throw new IllegalStateException("Dịch vụ AI trả về nội dung rỗng.");
            }
            return result;
        } catch (RestClientResponseException e) {
            throw new AiException(reasonOf(e), e);
        } catch (ResourceAccessException e) {
            throw new AiException("Chưa kết nối được dịch vụ AI, hoặc dịch vụ trả lời quá lâu.", e);
        }
    }

    /** Lỗi có tên của FastAPI có detail là chuỗi. Lỗi 422 tự sinh có detail là danh sách, không đưa ra ngoài. */
    private static String reasonOf(RestClientResponseException e) {
        try {
            var body = e.getResponseBodyAs(ErrorBody.class);
            if (body != null && body.detail() instanceof String detail && detail.length() <= MAX_REASON) {
                return detail;
            }
        } catch (RestClientException | IllegalStateException unreadable) {
            e.addSuppressed(unreadable);
        }
        return "Dịch vụ AI đang gặp lỗi.";
    }
}
