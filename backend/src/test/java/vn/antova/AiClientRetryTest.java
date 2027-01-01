package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;

/** Lỗi nào của dịch vụ AI được phép chạy lại. Không cần Spring, dựng một máy chủ HTTP giả trên máy. */
class AiClientRetryTest {

    @ParameterizedTest
    @CsvSource({"502,false,true", "503,false,true", "504,false,true", "503,true,true", "504,true,true",
            "502,true,false", "500,false,false", "422,true,false", "400,false,false"})
    void chiLoiTamThoiMoiDuocChayLai(int status, boolean named, boolean retryable) throws IOException {
        var server = server(status, named ? "{\"detail\":\"AI trả sai mẫu.\"}" : "<html>Bad gateway</html>");
        try {
            assertThat(errorFrom(server.getAddress().getPort()).isRetryable()).isEqualTo(retryable);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void matKetNoiThiDuocChayLai() throws IOException {
        var server = server(200, "{}");
        var port = server.getAddress().getPort();
        server.stop(0);

        assertThat(errorFrom(port).isRetryable()).isTrue();
    }

    private static HttpServer server(int status, String body) throws IOException {
        var server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            var bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getRequestBody().readAllBytes();
            exchange.getResponseHeaders().add("Content-Type", body.startsWith("{") ? "application/json" : "text/html");
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
        return server;
    }

    private static AiException errorFrom(int port) {
        var host = InetAddress.getLoopbackAddress().getHostAddress();
        var client = new AiClient("http://" + (host.contains(":") ? "[" + host + "]" : host) + ":" + port);
        try {
            client.extractRequirements("IB1", List.of());
        } catch (AiException e) {
            return e;
        }
        throw new AssertionError("Phải ném AiException");
    }
}
