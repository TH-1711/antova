package vn.antova.common.ai;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Cửa duy nhất gọi sang FastAPI. Chỉ lớp job được dùng, vì lệnh gọi có thể mất hàng chục giây. */
@Component
public class AiClient {

    public record ExtractedRequirement(String name, String condition, int page, String quote, String severity) {}

    private record ExtractRequest(String tenderCode) {}

    private record ExtractResponse(List<ExtractedRequirement> requirements) {}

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

    public List<ExtractedRequirement> extractRequirements(String tenderCode) {
        var response = http.post().uri("/v1/requirement-extractions")
                .body(new ExtractRequest(tenderCode))
                .retrieve()
                .body(ExtractResponse.class);
        if (response == null || response.requirements() == null) {
            throw new IllegalStateException("Dịch vụ AI trả về nội dung rỗng.");
        }
        return response.requirements();
    }
}
