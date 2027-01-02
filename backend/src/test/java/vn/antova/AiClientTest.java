package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jayway.jsonpath.JsonPath;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import vn.antova.aihub.dto.PageData;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;
import vn.antova.common.web.ApiException;
import vn.antova.riskradar.dto.RelevantCase;

/** JSON thật giữa AiClient và dịch vụ AI, kiểm với một server giả trên máy, không bật Spring. */
class AiClientTest {

    private static final UUID COMPANY = UUID.randomUUID();
    private static final UUID TENDER = UUID.randomUUID();

    private final AtomicReference<String> sent = new AtomicReference<>();
    private final AtomicReference<String> reply = new AtomicReference<>();
    private final AtomicReference<String> asked = new AtomicReference<>();
    private final AtomicReference<Integer> status = new AtomicReference<>(200);
    private HttpServer server;
    private AiClient client;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            sent.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            var found = reply.get() != null;
            var body = (found ? reply.get() : "{\"detail\":\"Not Found\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            asked.set(exchange.getRequestMethod() + " " + exchange.getRequestURI());
            exchange.sendResponseHeaders(found ? status.get() : 404, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        client = new AiClient("http://127.0.0.1:" + server.getAddress().getPort());
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    @Test
    void hoiDapGuiCongTyVaGoiThauRoiNhanGiaiThich() {
        reply.set("""
                {"mode":"MOCK","found":true,"answer":"Có","citations":[],"explanation":{"read":[1,2]}}
                """);

        var result = client.answer(COMPANY, TENDER, "Cần gì?", Map.of(), List.of(), List.of());

        assertThat(JsonPath.<String>read(sent.get(), "$.companyId")).isEqualTo(COMPANY.toString());
        assertThat(JsonPath.<String>read(sent.get(), "$.tenderId")).isEqualTo(TENDER.toString());
        assertThat(result.explanationJson()).isEqualTo("{\"read\":[1,2]}");
        assertThat(JsonPath.<List<?>>read(sent.get(), "$.lossCases")).isEmpty();
    }

    @Test
    void hoiDapGuiCaTruotCungDangVoiQuetRuiRo() {
        reply.set("{\"mode\":\"MOCK\",\"found\":false,\"answer\":\"Không\",\"citations\":[]}");
        var lossCase = new RelevantCase(
                UUID.randomUUID(), "Ca A", "Phần mềm", "Thiếu", "Đủ", "NOT_PROVEN", "METRIC", List.of(TENDER), true);

        client.answer(COMPANY, TENDER, "?", Map.of(), List.of(), List.of(lossCase));

        assertThat(JsonPath.<Map<String, Object>>read(sent.get(), "$.lossCases[0]")).isEqualTo(Map.of(
                "id", lossCase.id().toString(), "title", "Ca A", "category", "Phần mềm",
                "reason", "Thiếu", "lesson", "Đủ", "cause", "NOT_PROVEN", "matchedBy", "METRIC",
                "requirementIds", List.of(TENDER.toString()), "hasSource", true));
    }

    @Test
    void dichVuCuKhongTraGiaiThich() {
        reply.set("{\"mode\":\"MOCK\",\"found\":false,\"answer\":\"Không\",\"citations\":[]}");
        assertThat(client.answer(COMPANY, TENDER, "?", Map.of(), List.of(), List.of()).explanationJson()).isNull();

        reply.set("""
                {"mode":"MOCK","warnings":[{"title":"a","detail":"b","severity":"LOW","lossCaseId":"c",
                "page":1,"quote":"d","explanation":null}]}
                """);
        var warnings = client.scanRisks(Map.of(), List.of(), List.of()).warnings();
        assertThat(warnings.getFirst().explanationJson()).isNull();
    }

    @Test
    void hoiDapDocCacCaTruotDaDuaVao() {
        reply.set("{\"mode\":\"MOCK\",\"found\":true,\"answer\":\"Có\",\"citations\":[],\"caseIds\":[\"a\",\"b\"]}");
        assertThat(client.answer(COMPANY, TENDER, "?", Map.of(), List.of(), List.of()).caseIds())
                .containsExactly("a", "b");

        for (var missing : new String[] {"", ",\"caseIds\":null"}) {
            reply.set("{\"mode\":\"MOCK\",\"found\":false,\"answer\":\"Không\",\"citations\":[]" + missing + "}");
            assertThat(client.answer(COMPANY, TENDER, "?", Map.of(), List.of(), List.of()).caseIds()).isEmpty();
        }
    }

    @Test
    void luotChamGuiDungTenTruongVaDocGoiY() {
        reply.set("""
                {"mode":"API","reply":"Đủ","proposal":{"field":"finance.avg_revenue","value":6200000000,"unit":"VND"},
                "asked":{"requirementId":"yc-1","field":"finance.avg_revenue"}}
                """);

        var result = client.scoreTurn(Map.of("dossierId", "d"), List.of(), List.of(), "");

        assertThat(JsonPath.<String>read(sent.get(), "$.score.dossierId")).isEqualTo("d");
        assertThat(JsonPath.<String>read(sent.get(), "$.message")).isEmpty();
        assertThat(JsonPath.<List<?>>read(sent.get(), "$.details")).isEmpty();
        assertThat(JsonPath.<List<?>>read(sent.get(), "$.history")).isEmpty();
        assertThat(result.proposal().value()).isEqualByComparingTo("6200000000");
        assertThat(result.asked().requirementId()).isEqualTo("yc-1");

        reply.set("{\"mode\":\"MOCK\",\"reply\":\"a\",\"proposal\":null,\"asked\":null}");
        var bare = client.scoreTurn(Map.of(), List.of(), List.of(), "");
        assertThat(bare.proposal()).isNull();
        assertThat(bare.asked()).isNull();
    }

    @Test
    void timTinChiGuiChuDauTuVaTinhRoiDocKetQua() {
        reply.set("""
                {"mode":"API","scanned":100,"since":"2026-12-07T13:49:41+07:00",
                 "until":"2026-12-31T22:18:13+07:00","items":[{"title":"Hủy thầu","url":"https://baodauthau.vn/a.html",
                 "publishedAt":"2026-12-31T22:18:13+07:00","mention":"INVESTOR","label":"CANCELLED","quote":"bị hủy"}]}""");

        var result = client.findNews("Sở A", "Hà Nội");

        Map<String, Object> body = JsonPath.read(sent.get(), "$");
        assertThat(body).isEqualTo(Map.of("investor", "Sở A", "province", "Hà Nội"));
        assertThat(result.items().getFirst().publishedAt()).isEqualTo("2026-12-31T15:18:13Z");
        assertThat(result.items().getFirst().label()).isEqualTo("CANCELLED");
        assertThat(result.scanned()).isEqualTo(100);
    }

    @Test
    void lapChiMucGuiTungTrangVaDocSoDem() {
        reply.set("""
                {"clauses":317,"links":116,"unresolvedLinks":[{"page":47,"quote":"Mục 5"}],"emptyPages":[3]}
                """);

        var result = client.indexDocument(COMPANY, TENDER, List.of(new PageData(1, "Trang một")));

        assertThat(result.clauses()).isEqualTo(317);
        assertThat(result.links()).isEqualTo(116);
        assertThat(JsonPath.<String>read(sent.get(), "$.companyId")).isEqualTo(COMPANY.toString());
        assertThat(JsonPath.<String>read(sent.get(), "$.tenderId")).isEqualTo(TENDER.toString());
        assertThat(JsonPath.<Integer>read(sent.get(), "$.pages[0].page")).isEqualTo(1);
        assertThat(JsonPath.<String>read(sent.get(), "$.pages[0].text")).isEqualTo("Trang một");
    }

    @Test
    void khongTimThayDuongDanChiMucThiBaoLoiAi() {
        assertThatThrownBy(() -> client.indexDocument(COMPANY, TENDER, List.of()))
                .isInstanceOf(AiException.class)
                .hasMessage(
                        "Dịch vụ AI không tìm thấy lệnh này: địa chỉ dịch vụ AI sai, hoặc dịch vụ AI cũ hơn backend.");
    }

    /** Kiểu của module đọc thẳng RunView của ai-service. Trường không khai thì bỏ qua. */
    record Run(UUID id, boolean busy, String interaction, List<Task> tasks) {}

    record Task(String agent, String status, String interaction, List<String> actions) {}

    @Test
    void luotAgentGuiDungDuongDanVaDocVeKieuCuaModule() {
        var run = UUID.randomUUID();
        reply.set("""
                {"id":"%s","bidId":"%s","mode":"MOCK","busy":false,"interaction":"DECISION","tasks":[
                {"agent":"finance","section":"CAPABILITY","status":"WAITING_USER","version":1,"draft":"x",
                "interaction":"DECISION","actions":["APPROVE","RETURN"],"step":null}]}
                """.formatted(run, UUID.randomUUID()));

        var started = client.startAgentRun(Map.of("runId", run, "agents", List.of("finance")), Run.class);
        assertThat(asked.get()).isEqualTo("POST /v1/agent-runs");
        assertThat(JsonPath.<String>read(sent.get(), "$.runId")).isEqualTo(run.toString());
        assertThat(started.tasks().getFirst().actions()).containsExactly("APPROVE", "RETURN");

        assertThat(client.getAgentRun(run, COMPANY, Run.class).interaction()).isEqualTo("DECISION");
        assertThat(asked.get()).isEqualTo("GET /v1/agent-runs/%s?companyId=%s".formatted(run, COMPANY));

        client.getAgentEvents(run, COMPANY, 7, Run.class);
        assertThat(asked.get()).isEqualTo("GET /v1/agent-runs/%s/events?companyId=%s&after=7".formatted(run, COMPANY));

        client.replyAgentRun(run, COMPANY, "finance", Map.of("action", "APPROVE", "version", 1), Run.class);
        assertThat(asked.get())
                .isEqualTo("POST /v1/agent-runs/%s/tasks/finance/replies?companyId=%s".formatted(run, COMPANY));
        assertThat(JsonPath.<String>read(sent.get(), "$.action")).isEqualTo("APPROVE");
    }

    @Test
    void loiCoMaCuaLuotAgentGiuMaVaLoiBaoChoNguoiDung() {
        status.set(409);
        reply.set("""
                {"detail":{"code":"DRAFT_CHANGED","message":"Bản nháp đã đổi, hãy xem bản mới.","problems":[]}}
                """);
        assertThatThrownBy(() -> client.getAgentRun(UUID.randomUUID(), COMPANY, Run.class))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.code()).isEqualTo("agent_state_changed");
                    assertThat(e.status().value()).isEqualTo(409);
                    assertThat(e).hasMessage("Bản nháp đã đổi, hãy xem bản mới.");
                });

        status.set(422);
        reply.set("""
                {"detail":{"code":"INPUT_REJECTED","message":"Đầu vào bị từ chối.","problems":[
                {"code":"BID_PRICE_FOUND","level":"BLOCKER","text":"Có giá dự thầu ở ghi chú."}]}}
                """);
        assertThatThrownBy(() -> client.startAgentRun(Map.of(), Run.class))
                .isInstanceOfSatisfying(ApiException.class, e -> {
                    assertThat(e.code()).isEqualTo("input_rejected");
                    assertThat(e.status().value()).isEqualTo(422);
                    assertThat(e).hasMessage("Đầu vào bị từ chối. Có giá dự thầu ở ghi chú.");
                });

        status.set(503);
        reply.set("{\"detail\":{\"code\":\"DATABASE_REQUIRED\",\"message\":\"Chưa bật được.\",\"problems\":[]}}");
        assertThatThrownBy(() -> client.startAgentRun(Map.of(), Run.class))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("ai_unavailable"));
    }

    @Test
    void loiKhongCoMaCuaLuotAgentVanLaLoiAiChung() {
        status.set(422);
        reply.set("{\"detail\":[{\"loc\":[\"body\",\"agents\"],\"msg\":\"Field required\"}]}");
        assertThatThrownBy(() -> client.startAgentRun(Map.of(), Run.class))
                .isInstanceOf(AiException.class).hasMessage("Dịch vụ AI đang gặp lỗi.");
    }
}
