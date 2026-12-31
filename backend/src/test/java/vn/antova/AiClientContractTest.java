package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.persistence.AiMode;

/** AiClient đọc đúng JSON mà FastAPI trả. Phía FastAPI kiểm cùng tập tên trường trong tests/test_api.py. */
class AiClientContractTest {

    private HttpServer server;

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void docDuocLoaiYeuCauVaChapNhanThieuLoai() throws IOException {
        var client = clientReplying("""
                {"mode":"MOCK","requirements":[
                  {"name":"A","condition":"B","page":4,"quote":"C","severity":"Gây loại","field":"bid_security.days"},
                  {"name":"A","condition":"B","page":4,"quote":"C","severity":"Gây loại","field":null},
                  {"name":"A","condition":"B","page":4,"quote":"C","severity":"Gây loại"}]}
                """);

        var result = client.extractRequirements("IB1", List.of());

        assertThat(result.mode()).isEqualTo(AiMode.MOCK);
        assertThat(result.requirements()).containsExactly(
                new ExtractedRequirement("A", "B", 4, "C", "Gây loại", "bid_security.days"),
                new ExtractedRequirement("A", "B", 4, "C", "Gây loại", null),
                new ExtractedRequirement("A", "B", 4, "C", "Gây loại", null));
    }

    private AiClient clientReplying(String json) throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/v1/requirement-extractions", exchange -> {
            var body = json.getBytes(StandardCharsets.UTF_8);
            exchange.getRequestBody().readAllBytes();
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        return new AiClient("http://127.0.0.1:" + server.getAddress().getPort());
    }
}
