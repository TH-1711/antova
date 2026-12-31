package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

/** MockMvc bỏ qua giới hạn multipart của Tomcat, nên phần này phải gọi qua server thật. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        // Database riêng: hai ngữ cảnh Spring không chạy Liquibase chung một database H2 được.
        properties = "spring.datasource.url=jdbc:h2:mem:antova_server;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
@ActiveProfiles("test")
class CapabilityUploadServerTest {

    private static final int MB = 1024 * 1024;

    private final HttpClient client = HttpClient.newHttpClient();

    @LocalServerPort
    int port;

    @ParameterizedTest
    @ValueSource(ints = {10 * MB + 1, 12 * MB, 20 * MB, 60 * MB})
    void fileQuaLonNhanDuocPhanHoi413(int size) throws Exception {
        var response = upload(register(), size);

        assertThat(response.statusCode()).isEqualTo(413);
        assertThat(JsonPath.<String>read(response.body(), "$.error.code")).isEqualTo("file_too_large");
    }

    @ParameterizedTest
    @ValueSource(ints = {10 * MB})
    void fileDungGioiHanVaTenTiengVietQuaDuocServerThat(int size) throws Exception {
        var response = upload(register(), size);

        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(JsonPath.<String>read(response.body(), "$.data.fileName")).isEqualTo("Hợp đồng.pdf");
    }

    private String register() throws IOException, InterruptedException {
        var request = request("/api/v1/auth/register")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(ApiTestSupport.registration(ApiTestSupport.newEmail())));
        var body = client.send(request.build(), HttpResponse.BodyHandlers.ofString()).body();
        return "Bearer " + JsonPath.read(body, "$.data.token");
    }

    private HttpResponse<String> upload(String token, int size) throws IOException, InterruptedException {
        var body = new ByteArrayOutputStream();
        body.write(("--ranh\r\nContent-Disposition: form-data; name=\"file\"; filename=\"Hợp đồng.pdf\"\r\n"
                + "Content-Type: application/pdf\r\n\r\n").getBytes(StandardCharsets.UTF_8));
        body.write(CapabilityTestSupport.bytes(CapabilityTestSupport.PDF_HEAD, size));
        body.write("\r\n--ranh--\r\n".getBytes(StandardCharsets.UTF_8));
        var request = request("/api/v1/capabilities/files")
                .header("Authorization", token)
                .header("Content-Type", "multipart/form-data; boundary=ranh")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()));
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
    }
}
