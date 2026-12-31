package vn.antova.common.ai;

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
 * Cửa duy nhất gọi sang FastAPI. Chỉ lớp job được dùng, vì lệnh gọi có thể mất hàng chục giây.
 * Tham số kiểu Object là DTO của module, vì common không được biết module nào. JSON của chúng phải khớp
 * ai-service/app/shared.py, và được kiểm tra bằng test hợp đồng trong ai-service/tests.
 */
@Component
public class AiClient {

    /** Khớp với HEADER trong ai-service/app/internal_key.py. Đổi thì đổi cả hai cùng test hợp đồng hai phía. */
    private static final String KEY_HEADER = "X-Antova-Ai-Key";

    private static final int MAX_REASON = 300;

    public record ExtractedRequirement(String name, String condition, int page, String quote, String severity) {}

    public record Source(int page, String quote) {}

    public record FoundWarning(
            String title, String detail, String severity, String lossCaseId, int page, String quote) {}

    public record ExtractResult(AiMode mode, List<ExtractedRequirement> requirements) {}

    public record DraftResult(AiMode mode, String content, List<Source> citations) {}

    public record AnswerResult(AiMode mode, boolean found, String answer, List<Source> citations) {}

    public record RiskResult(AiMode mode, List<FoundWarning> warnings) {}

    private record ModeResult(AiMode mode) {}

    private record ErrorBody(Object detail) {}

    private final RestClient http;
    private final RestClient quickHttp;

    public AiClient(
            @Value("${antova.ai.base-url}") String baseUrl, @Value("${antova.ai.internal-key}") String internalKey) {
        var key = internalKey.strip();
        // Kiểm trước, vì HttpClient đưa nguyên giá trị header sai vào câu báo lỗi và câu đó sẽ vào log.
        if (!key.matches("[!-~]*")) {
            throw new IllegalStateException(
                    "ANTOVA_AI_INTERNAL_KEY chỉ được có chữ không dấu, số và ký hiệu, không có dấu cách.");
        }
        this.http = client(baseUrl, key, Duration.ofSeconds(60));
        this.quickHttp = client(baseUrl, key, Duration.ofSeconds(10));
    }

    private static RestClient client(String baseUrl, String key, Duration readTimeout) {
        // HTTP/1.1: Uvicorn không hỗ trợ nâng cấp lên HTTP/2.
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2))
                .build());
        factory.setReadTimeout(readTimeout);
        var builder = RestClient.builder().baseUrl(baseUrl).requestFactory(factory);
        return (key.isEmpty() ? builder : builder.defaultHeader(KEY_HEADER, key)).build();
    }

    /** Chế độ FastAPI đang chạy. Ném lỗi khi chưa hỏi được, không đoán. */
    public AiMode mode() {
        var result = quickHttp.get().uri("/v1/mode").retrieve().body(ModeResult.class);
        if (result == null || result.mode() == null) {
            throw new IllegalStateException("Dịch vụ AI không báo chế độ.");
        }
        return result.mode();
    }

    /** realAiAllowed lấy từ AiAccess. Ở chế độ api, FastAPI từ chối khi cờ này không bật. */
    public ExtractResult extractRequirements(String tenderCode, List<?> pages, boolean realAiAllowed) {
        return post("/v1/requirement-extractions",
                Map.of("tenderCode", tenderCode, "pages", pages, "realAiAllowed", realAiAllowed),
                ExtractResult.class);
    }

    public DraftResult writeDraft(String kind, Object context, boolean realAiAllowed) {
        return post("/v1/drafts", Map.of("kind", kind, "context", context, "realAiAllowed", realAiAllowed),
                DraftResult.class);
    }

    public AnswerResult answer(String question, Object context, List<?> pages, boolean realAiAllowed) {
        return post("/v1/answers",
                Map.of("question", question, "context", context, "pages", pages, "realAiAllowed", realAiAllowed),
                AnswerResult.class);
    }

    public RiskResult scanRisks(Object context, List<?> drafts, List<?> lossCases, boolean realAiAllowed) {
        return post("/v1/risk-scans",
                Map.of("context", context, "drafts", drafts, "lossCases", lossCases, "realAiAllowed", realAiAllowed),
                RiskResult.class);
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
