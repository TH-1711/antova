package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.RiskResult;
import vn.antova.common.ai.AiClient.ScoreResult;
import vn.antova.common.ai.AiClient.ScoreRow;
import vn.antova.common.persistence.AiMode;
import vn.antova.riskradar.dto.RelevantCase;

/** Ghi lý do trượt từ gói đã trượt, rồi so với các yêu cầu của một gói thầu. */
class LossReasonTest extends DossierTestSupport {

    @Autowired
    JdbcTemplate jdbc;

    private static final String CASES = "/api/v1/loss-cases";
    /** Gói khác với gói đã trượt. */
    private static final String NEXT = "/api/v1/tenders/00000000-0000-4000-8000-000000000002";
    private static final String MATCHES = NEXT + "/loss-matches";

    @Test
    void ghiLyDoChepYeuCauVaKetQuaChamCuaGoiDaTruot() throws Exception {
        var token = register(newEmail());
        var requirement = extractAndConfirm(token);
        var bid = lostBid(token, requirement);

        record(token, reason(bid, requirement, "LACK_CAPACITY", "")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.bidId").value(idOf(bid)))
                .andExpect(jsonPath("$.data.cause").value("LACK_CAPACITY"))
                .andExpect(jsonPath("$.data.missedClarification").value(false))
                .andExpect(jsonPath("$.data.requirement.name").value("Hợp đồng tương tự"))
                .andExpect(jsonPath("$.data.requirement.condition").value(">= 900 triệu"))
                .andExpect(jsonPath("$.data.requirement.group").value("kinh_nghiem"))
                .andExpect(jsonPath("$.data.requirement.page").value(22))
                .andExpect(jsonPath("$.data.requirement.scoredAs").value("khong_dat"))
                .andExpect(jsonPath("$.data.source").isEmpty());

        read(CASES + "?bidId=" + idOf(bid), token).andExpect(jsonPath("$.data.length()").value(1));
        read(CASES + "?bidId=" + idOf(bid), register(newEmail())).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void goiSauDuocNhacVeCaCungChiSoConCongTyKhacThiKhong() throws Exception {
        var token = register(newEmail());
        var requirement = extractAndConfirm(token);
        record(token, reason(lostBid(token, requirement), requirement, "LACK_CAPACITY", "")).andExpect(status().isCreated());

        var next = extractAndConfirm(token, NEXT);
        read(MATCHES, token).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].matchedBy").value("METRIC"))
                .andExpect(jsonPath("$.data[0].requirementIds.length()").value(1))
                .andExpect(jsonPath("$.data[0].requirementIds[0]").value(next))
                .andExpect(jsonPath("$.data[0].lossCase.lesson").value("Tìm liên danh"));

        // Gói đã trượt không tự cảnh báo về chính nó.
        read(TENDER + "/loss-matches", token).andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(0));
        var stranger = register(newEmail());
        extractAndConfirm(stranger, NEXT);
        read(MATCHES, stranger).andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(get(MATCHES)).andExpect(status().isUnauthorized());
    }

    @Test
    void yeuCauTuNhapChiKhopTheoNhomVaNhomKhacThiKhongKhop() throws Exception {
        var token = register(newEmail());
        var bid = lostBid(token, extractAndConfirm(token));
        record(token, manual(bid, "Uy tín nhà thầu", "kinh_nghiem")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.requirement.page").isEmpty());
        record(token, manual(bid, "Bảo hành tại chỗ", "bao_hanh")).andExpect(status().isCreated());

        extractAndConfirm(token, NEXT);
        // Nhóm kinh_nghiem có hai yêu cầu: hợp đồng tương tự và một yêu cầu không đo được bằng chỉ số.
        read(MATCHES, token).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].matchedBy").value("GROUP"))
                .andExpect(jsonPath("$.data[0].requirementIds.length()").value(2))
                .andExpect(jsonPath("$.data[*].lossCase.requirement.name").value(not(hasItem("Bảo hành tại chỗ"))));
    }

    @Test
    void chiSoOtherKhongTinhLaCungChiSo() throws Exception {
        var token = register(newEmail());
        extractAndConfirm(token);
        var other = requirementNamed(token, TENDER, "Uy tín");
        record(token, reason(lostBid(token, other), other, "NOT_PROVEN", "")).andExpect(status().isCreated());

        extractAndConfirm(token, NEXT);
        read(MATCHES, token).andExpect(jsonPath("$.data[0].matchedBy").value("GROUP"));
    }

    @Test
    void thuaGiaKhongCanYeuCauVaKhongNhacOGoiSau() throws Exception {
        var token = register(newEmail());
        var bid = lostBid(token, extractAndConfirm(token));
        var body = """
                {"title":"Thua giá","category":"Phần mềm","reason":"Cao hơn đơn vị trúng","lesson":"Xem lại chi phí",
                 "bidId":"%s","cause":"PRICE"}
                """.formatted(idOf(bid));

        record(token, body).andExpect(status().isCreated()).andExpect(jsonPath("$.data.requirement").isEmpty());
        record(token, body).andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("loss_case_exists"));
        extractAndConfirm(token, NEXT);
        read(MATCHES, token).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void canCuDuocLuuVaThieuCauTrichThiBaoDungO() throws Exception {
        var token = register(newEmail());
        var requirement = extractAndConfirm(token);
        var bid = lostBid(token, requirement);

        record(token, reason(bid, requirement, "NOT_PROVEN", ",\"source\":{\"document\":\"Thông báo\",\"quote\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.details[0].field").value("source.quote"));
        record(token, reason(bid, requirement, "NOT_PROVEN",
                ",\"missedClarification\":true,\"source\":{\"document\":\"Thông báo\",\"page\":2,\"quote\":\"Không đạt\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.missedClarification").value(true))
                .andExpect(jsonPath("$.data.source.page").value(2));
    }

    @Test
    void chiGhiDuocChoGoiDaTruotCuaMinhVaYeuCauCuaGoiDo() throws Exception {
        var token = register(newEmail());
        var requirement = extractAndConfirm(token);
        var bid = saveBid(token);
        record(token, reason(bid, requirement, "NOT_PROVEN", "")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("bid_not_lost"));
        lose(bid, token);

        var stranger = register(newEmail());
        record(stranger, reason(bid, requirement, "NOT_PROVEN", "")).andExpect(status().isNotFound());
        var foreign = extractAndConfirm(stranger);
        record(token, reason(bid, foreign, "NOT_PROVEN", "")).andExpect(status().isNotFound());
        record(token, reason(bid, requirement, "WRONG", "")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("unknown_cause"));
        record(token, manual(bid, "Uy tín", "nhom_la")).andExpect(status().isBadRequest());
        record(token, """
                {"title":"T","category":"Phần mềm","reason":"R","lesson":"L","bidId":"%s","cause":"NOT_PROVEN"}
                """.formatted(idOf(bid))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("requirement_missing"));
    }

    @Test
    void ghiHaiLanCungYeuCauThiBaoDaCo() throws Exception {
        var token = register(newEmail());
        var requirement = extractAndConfirm(token);
        var bid = lostBid(token, requirement);
        record(token, reason(bid, requirement, "NOT_PROVEN", "")).andExpect(status().isCreated());

        record(token, reason(bid, requirement, "LACK_CAPACITY", "")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("loss_case_exists"));
    }

    @Test
    void haiYeuCauCungTenCungTrangLaHaiCa() throws Exception {
        var token = register(newEmail());
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement("Nhân sự chủ chốt", "Trưởng nhóm", 30, "Trưởng nhóm 5 năm", "Gây loại"),
                new ExtractedRequirement("Nhân sự chủ chốt", "Kỹ sư", 30, "Kỹ sư 3 năm", "Gây loại"))));
        var ids = extractedIds(token, TENDER);
        var bid = saveBid(token);
        lose(bid, token);

        for (var id : ids) {
            record(token, reason(bid, id, "NOT_PROVEN", "")).andExpect(status().isCreated());
        }
    }

    @Test
    void luiLaiChoKetQuaThiCaDaGhiKhongNhacNua() throws Exception {
        var token = register(newEmail());
        var requirement = extractAndConfirm(token);
        var bid = lostBid(token, requirement);
        record(token, reason(bid, requirement, "LACK_CAPACITY", "")).andExpect(status().isCreated());
        extractAndConfirm(token, NEXT);

        move(bid, "SUBMITTED", token);
        read(MATCHES, token).andExpect(jsonPath("$.data.length()").value(0));
        move(bid, "LOST", token);
        read(MATCHES, token).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void nhieuCaCuaMotChiSoKhongDayMatCaCuaChiSoKhac() throws Exception {
        var token = register(newEmail());
        extractAndConfirm(token, NEXT);
        var company = ExplanationTest.companyOf(token);
        for (int i = 0; i < 40; i++) {
            insertCase(company, "similar_contract_value", "kinh_nghiem", Instant.now());
        }
        insertCase(company, "personnel_experience", "nhan_su", Instant.now().minus(900, ChronoUnit.DAYS));

        read(MATCHES, token).andExpect(jsonPath("$.data[*].lossCase.requirement.group").value(hasItem("nhan_su")));
    }

    /** HSMT trích từ trước khi có nhóm: không biết ca nào liên quan, nên vẫn gửi để mô hình so. */
    @Test
    void goiChuaXepNhomVanGuiCaDaGanYeuCauChoLanQuet() throws Exception {
        var token = register(newEmail());
        insertCase(ExplanationTest.companyOf(token), "personnel_experience", "nhan_su", Instant.now());
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement("Bảo lãnh", ">= 150 ngày", 23, "Hiệu lực 150 ngày", "Gây loại"))));
        extractedIds(token, TENDER);
        when(aiClient.scanRisks(any(), anyList(), anyList())).thenReturn(new RiskResult(AiMode.MOCK, List.of()));
        var scan = mvc.perform(post(saveBid(token) + "/risk-scans").header("Authorization", token))
                .andExpect(status().isAccepted()).andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(scan, token)).isEqualTo("DONE");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<RelevantCase>> sent = ArgumentCaptor.forClass(List.class);
        verify(aiClient).scanRisks(any(), anyList(), sent.capture());
        assertThat(sent.getValue()).filteredOn(c -> c.title().equals("Ca thử"))
                .extracting(RelevantCase::matchedBy).containsExactly("TEXT");
    }

    @Test
    void caNhapTayKhongTheoGoiVanGhiDuocNhuTruoc() throws Exception {
        var token = register(newEmail());
        record(token, "{\"title\":\"Ca cũ\",\"category\":\"Phần mềm\",\"reason\":\"Thiếu\",\"lesson\":\"Đủ\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.cause").isEmpty())
                .andExpect(jsonPath("$.data.requirement").isEmpty());
        extractAndConfirm(token, NEXT);

        // Ca chưa gắn yêu cầu chỉ so được bằng chữ, nên không hiện ở màn đánh giá.
        read(MATCHES, token).andExpect(jsonPath("$.data.length()").value(0));
    }

    // ---- hàm dùng chung ----

    /** Ba yêu cầu: hai yêu cầu nhóm kinh nghiệm, một yêu cầu nhân sự. Trả mã của "Hợp đồng tương tự". */
    private String extractAndConfirm(String token) throws Exception {
        return extractAndConfirm(token, TENDER);
    }

    private String extractAndConfirm(String token, String tender) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                extracted("Hợp đồng tương tự", ">= 900 triệu", 22, "similar_contract_value", "kinh_nghiem"),
                extracted("Uy tín", "Không vi phạm", 23, "other", "kinh_nghiem"),
                extracted("Quản lý dự án", ">= 5 năm", 30, "personnel_experience", "nhan_su"))));
        for (var id : extractedIds(token, tender)) {
            mvc.perform(json(patch("/api/v1/requirements/" + id), "{\"confirmed\":true}").header("Authorization", token))
                    .andExpect(status().isOk());
        }
        return requirementNamed(token, tender, "Hợp đồng tương tự");
    }

    private List<String> extractedIds(String token, String tender) throws Exception {
        var location = mvc.perform(post(tender + "/extractions").header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        return JsonPath.read(
                read(location, token).andReturn().getResponse().getContentAsString(), "$.data.requirements[*].id");
    }

    private void insertCase(UUID company, String metric, String group, Instant createdAt) {
        jdbc.update("""
                insert into loss_case (id, company_id, title, category, reason, lesson, created_at, cause,
                    requirement_name, requirement_group, requirement_metric)
                values (?, ?, 'Ca thử', 'Phần mềm', 'Thiếu', 'Đủ', ?, 'NOT_PROVEN', 'Yêu cầu', ?, ?)
                """, UUID.randomUUID(), company, Timestamp.from(createdAt), group, metric);
    }

    private static ExtractedRequirement extracted(String name, String condition, int page, String metric, String group) {
        return new ExtractedRequirement(name, condition, page, name + " trong HSMT", "Gây loại",
                metric, ">=", new BigDecimal("900000000"), "VND", group, true, null);
    }

    private String requirementNamed(String token, String tender, String name) throws Exception {
        var body = read(tender + "/extractions", token).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.<List<String>>read(body, "$.data[0].requirements[?(@.name == '" + name + "')].id").getFirst();
    }

    /** Gói đã chấm requirement chưa đạt, đã nộp và đã trượt. */
    private String lostBid(String token, String requirement) throws Exception {
        var bid = saveBid(token);
        move(bid, "PREPARING", token);
        var row = new ScoreRow(requirement, "khong_dat", "gay_loai", "Có 700 triệu, yêu cầu từ 900 triệu", 22, List.of());
        when(aiClient.score(anyString(), anyList(), anyList()))
                .thenReturn(new ScoreResult(TENDER_ID.toString(), List.of(row), "chua_nop_duoc"));
        mvc.perform(json("/api/v1/score", "{\"dossier_id\":\"%s\"}".formatted(TENDER_ID)).header("Authorization", token))
                .andExpect(status().isOk());
        move(bid, "SUBMITTED", token);
        move(bid, "LOST", token);
        return bid;
    }

    private void lose(String bid, String token) throws Exception {
        for (var to : List.of("PREPARING", "SUBMITTED", "LOST")) {
            move(bid, to, token);
        }
    }

    private ResultActions record(String token, String body) throws Exception {
        return mvc.perform(json(CASES, body).header("Authorization", token));
    }

    private static String reason(String bid, String requirement, String cause, String more) {
        return """
                {"title":"Gói A: Hợp đồng tương tự","category":"Phần mềm","reason":"Chỉ có 700 triệu",
                 "lesson":"Tìm liên danh","bidId":"%s","requirementId":"%s","cause":"%s"%s}
                """.formatted(idOf(bid), requirement, cause, more);
    }

    private static String manual(String bid, String name, String group) {
        return """
                {"title":"T","category":"Phần mềm","reason":"R","lesson":"L","bidId":"%s","cause":"UNKNOWN",
                 "requirementName":"%s","requirementGroup":"%s"}
                """.formatted(idOf(bid), name, group);
    }

    private static String idOf(String bid) {
        return bid.substring(bid.lastIndexOf('/') + 1);
    }
}
