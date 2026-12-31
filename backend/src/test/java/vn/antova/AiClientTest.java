package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxyUtil;
import ch.qos.logback.core.read.ListAppender;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.slf4j.LoggerFactory;
import vn.antova.aihub.dto.ExtractionRequested;
import vn.antova.aihub.job.ExtractionJob;
import vn.antova.aihub.service.ExtractionService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;

/** Hợp đồng HTTP với FastAPI, phía backend. Phía kia là ai-service/tests/test_internal_key.py và test_api.py. */
class AiClientTest {

    /** Viết thẳng tên header, vì đây là hợp đồng với ai-service/app/internal_key.py. */
    private static final String HEADER = "X-Antova-Ai-Key";
    private static final String KEY = "khoa-noi-bo-chi-dung-cho-test";

    /** Khóa là null khi lệnh không gửi header. */
    private record Call(String path, String key) {}

    private final List<Call> calls = new ArrayList<>();
    private HttpServer server;
    private int status = 200;
    private String reply = "{}";

    @BeforeEach
    void batFastApiGia() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            exchange.getRequestBody().readAllBytes();
            calls.add(new Call(exchange.getRequestURI().getPath(), exchange.getRequestHeaders().getFirst(HEADER)));
            var body = reply.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
    }

    @AfterEach
    void tatFastApiGia() {
        server.stop(0);
    }

    @ParameterizedTest
    @EnumSource(AiMode.class)
    void moiLenhGuiKhoaVaGiuCheDo(AiMode mode) {
        var client = client(" " + KEY + " ");
        reply = """
                {"mode":"%s","requirements":[],"content":"a","found":true,"answer":"a","citations":[],"warnings":[]}
                """.formatted(mode);
        assertThat(client.mode()).isEqualTo(mode);
        assertThat(client.extractRequirements("IB1", List.of(), true).mode()).isEqualTo(mode);
        assertThat(client.writeDraft("TECHNICAL", Map.of(), true).mode()).isEqualTo(mode);
        assertThat(client.answer("Cần gì?", Map.of(), List.of(), true).mode()).isEqualTo(mode);
        assertThat(client.scanRisks(Map.of(), List.of(), List.of(), true).mode()).isEqualTo(mode);
        assertThat(calls).containsExactly(
                new Call("/v1/mode", KEY),
                new Call("/v1/requirement-extractions", KEY),
                new Call("/v1/drafts", KEY),
                new Call("/v1/answers", KEY),
                new Call("/v1/risk-scans", KEY));
    }

    @Test
    void chuaDatKhoaThiKhongGuiHeader() {
        reply = "{\"mode\":\"MOCK\"}";
        assertThat(client("").mode()).isEqualTo(AiMode.MOCK);
        assertThat(calls).containsExactly(new Call("/v1/mode", null));
    }

    @Test
    void thieuTrangHoacCauTrichThiGiuLoiBao() {
        for (int code : new int[] {422, 502}) {
            status = code;
            reply = "{\"detail\":\"Lời báo %d\"}".formatted(code);
            assertThatThrownBy(() -> client(KEY).extractRequirements("IB1", List.of(), true))
                    .isInstanceOf(AiException.class).hasMessage("Lời báo " + code);
        }
    }

    @Test
    void biTuChoiThiLogKhongCoKhoa() {
        status = 401;
        reply = "{\"detail\":\"Dịch vụ AI từ chối yêu cầu.\"}";
        var service = mock(ExtractionService.class);
        var id = UUID.randomUUID();
        var log = logOf(() -> new ExtractionJob(client(KEY), service)
                .run(new ExtractionRequested(id, "IB1", List.of(), true)));
        assertThat(log).contains("Dịch vụ AI từ chối yêu cầu.").doesNotContain(KEY);
        verify(service).fail(id, "Dịch vụ AI từ chối yêu cầu.");
    }

    @Test
    void khoaSaiDangThiKhongKhoiDongVaKhongLoGiaTri() {
        for (var bad : List.of("bí-mật", "bi mat", "bi\nmat")) {
            assertThatThrownBy(() -> client(bad))
                    .hasMessageContaining("ANTOVA_AI_INTERNAL_KEY")
                    .hasMessageNotContaining(bad);
        }
    }

    private AiClient client(String key) {
        return new AiClient("http://127.0.0.1:" + server.getAddress().getPort(), key);
    }

    /** Mọi dòng log từ mức DEBUG, kèm cả chuỗi lỗi. */
    private static String logOf(Runnable action) {
        var root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
        var before = root.getLevel();
        var lines = new ListAppender<ILoggingEvent>();
        lines.start();
        root.addAppender(lines);
        root.setLevel(Level.DEBUG);
        try {
            action.run();
        } finally {
            root.setLevel(before);
            root.detachAppender(lines);
        }
        return List.copyOf(lines.list).stream()
                .map(e -> e.getFormattedMessage() + ThrowableProxyUtil.asString(e.getThrowableProxy()))
                .collect(Collectors.joining("\n"));
    }
}
