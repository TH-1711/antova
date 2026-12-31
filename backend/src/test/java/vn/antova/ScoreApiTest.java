package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** POST /api/v1/score: đầu vào, phân quyền và hợp đồng JSON. Quy tắc chấm nằm ở ScoreLogicTest. */
class ScoreApiTest extends RequirementTestSupport {

    private static final String SCORE = "/api/v1/score";
    private static final String OTHER_TENDER = "00000000-0000-4000-8000-000000000002";

    @Test
    void traKetQuaDungThuTuVaDungTenTruong() throws Exception {
        var token = register(newEmail());
        var location = extract(token);
        var contract = confirmed(location, 0, token);
        var guarantee = confirmed(location, 1, token);
        addContract(1_000_000_000L, token);

        var body = score(TENDER_ID, token, guarantee, contract)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dossier_id").value(TENDER_ID.toString()))
                .andExpect(jsonPath("$.data.conclusion").value("chua_nop_duoc"))
                .andReturn().getResponse().getContentAsString();

        assertThat(JsonPath.<Map<String, Object>>read(body, "$").keySet()).containsExactly("data");
        assertThat(JsonPath.<Map<String, Object>>read(body, "$.data").keySet())
                .containsExactlyInAnyOrder("dossier_id", "results", "conclusion");
        List<Map<String, Object>> results = JsonPath.read(body, "$.data.results");
        assertThat(results).hasSize(2).allSatisfy(r -> assertThat(r.keySet()).containsExactlyInAnyOrder(
                "requirement_id", "status", "severity", "reason", "page", "missing_docs"));
        assertThat(results.get(0)).containsEntry("requirement_id", guarantee)
                .containsEntry("status", "chua_ro").containsEntry("severity", "gay_loai").containsEntry("page", 3);
        assertThat(results.get(1)).containsEntry("requirement_id", contract)
                .containsEntry("status", "dat").containsEntry("severity", null).containsEntry("page", 1);
    }

    @Test
    void tinhTheoDatabaseKhongTheoNoiDungGuiLen() throws Exception {
        var token = register(newEmail());
        var id = confirmed(extract(token), 0, token);
        addContract(700_000_000L, token);
        var forged = """
                {"dossier_id":"%s","facts":[{"a":1}],"requirements":[{"id":"%s","label":"Hợp đồng",
                "condition":">= 1 VND","quote":"","page":99,"confirmed":true}]}
                """.formatted(TENDER_ID, id);

        send(forged, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.results[0].status").value("khong_dat"))
                .andExpect(jsonPath("$.data.results[0].page").value(1));
    }

    @Test
    void conYeuCauChuaXacNhanThiChuaSanSang() throws Exception {
        var token = register(newEmail());
        var id = confirmed(extract(token), 0, token);
        addContract(900_000_000L, token);

        score(TENDER_ID, token, id)
                .andExpect(jsonPath("$.data.results[0].status").value("dat"))
                .andExpect(jsonPath("$.data.conclusion").value("can_bo_sung"));
    }

    @Test
    void yeuCauCuaCongTyKhacGoiKhacHoacKhongTonTaiThiKhongTimThay() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var own = confirmed(extract(owner), 0, owner);
        var foreign = confirmed(extract(stranger), 0, stranger);

        assertNotFound(score(TENDER_ID, owner, foreign));
        assertNotFound(score(TENDER_ID, owner, own, foreign));
        assertNotFound(score(UUID.fromString(OTHER_TENDER), owner, own));
        assertNotFound(score(TENDER_ID, owner, UUID.randomUUID().toString()));

        // Đối chứng: 404 ở trên không phải do thiếu endpoint.
        score(TENDER_ID, owner, own).andExpect(status().isOk());
    }

    @Test
    void yeuCauCuaLanTrichCuThiKhongTimThay() throws Exception {
        var token = register(newEmail());
        var old = confirmed(extract(token), 0, token);
        extract(token);

        assertNotFound(score(TENDER_ID, token, old));
    }

    @Test
    void nangLucCuaCongTyKhacKhongAnhHuong() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var id = confirmed(extract(owner), 0, owner);
        addContract(5_000_000_000L, stranger);

        score(TENDER_ID, owner, id)
                .andExpect(jsonPath("$.data.results[0].status").value("chua_ro"))
                .andExpect(jsonPath("$.data.results[0].missing_docs[0]").value("bien_ban_nghiem_thu"));

        addContract(700_000_000L, owner);
        score(TENDER_ID, owner, id).andExpect(jsonPath("$.data.results[0].status").value("khong_dat"));
    }

    @Test
    void yeuCauChuaXacNhanThiBaoXungDot() throws Exception {
        var token = register(newEmail());
        var id = requirementId(extract(token), 0, token);

        score(TENDER_ID, token, id)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("requirement_not_confirmed"));
    }

    @Test
    void dauVaoSaiThiBaoTungO() throws Exception {
        var token = register(newEmail());
        var item = "{\"id\":\"" + UUID.randomUUID() + "\"}";

        assertInvalid("{\"requirements\":[" + item + "]}", token);
        assertInvalid(body(TENDER_ID, ""), token);
        assertInvalid("{\"dossier_id\":\"" + TENDER_ID + "\"}", token);
        assertInvalid(body(TENDER_ID, "{}"), token);
        assertInvalid(body(TENDER_ID, "null"), token);
        assertInvalid(body(TENDER_ID, String.join(",", Collections.nCopies(501, item))), token);
        // Đúng 500 mục thì qua được bước kiểm tra đầu vào.
        assertNotFound(send(body(TENDER_ID, String.join(",", Collections.nCopies(500, item))), token));
    }

    @Test
    void khongCoTokenThiBiChan() throws Exception {
        mvc.perform(json(SCORE, body(TENDER_ID, "{\"id\":\"" + UUID.randomUUID() + "\"}")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
    }

    private void assertInvalid(String body, String token) throws Exception {
        send(body, token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.details.length()").value(1))
                .andExpect(jsonPath("$.error.details[0].message").isNotEmpty());
    }

    private static void assertNotFound(ResultActions result) throws Exception {
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("not_found"));
    }

    private String confirmed(String location, int index, String token) throws Exception {
        var id = requirementId(location, index, token);
        review(id, "{}", token).andExpect(status().isOk());
        return id;
    }

    private void addContract(long amount, String token) throws Exception {
        var body = "{\"name\":\"Hợp đồng A\",\"amount\":%d}".formatted(amount);
        mvc.perform(json("/api/v1/capabilities?kind=CONTRACT", body).header("Authorization", token))
                .andExpect(status().isCreated());
    }

    private ResultActions score(UUID tenderId, String token, String... ids) throws Exception {
        var items = Stream.of(ids).map(id -> "{\"id\":\"" + id + "\"}").collect(Collectors.joining(","));
        return send(body(tenderId, items), token);
    }

    private ResultActions send(String body, String token) throws Exception {
        return mvc.perform(json(SCORE, body).header("Authorization", token));
    }

    private static String body(UUID tenderId, String items) {
        return "{\"dossier_id\":\"%s\",\"requirements\":[%s],\"facts\":[]}".formatted(tenderId, items);
    }
}
