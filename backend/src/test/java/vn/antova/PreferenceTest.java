package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import vn.antova.common.ai.AiClient.ReasonResult;
import vn.antova.common.ai.AiClient.ReasonSignal;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;
import vn.antova.forecast.dto.ReasonTender;

/** AI đọc lý do NO GO rồi đổi thứ hạng của gói khác, chỉ trong công ty đó và không bao giờ loại gói. */
class PreferenceTest extends TasteTestSupport {

    private static final String SIGNALS = "/api/v1/preference-signals";

    @Test
    void lyDoChungLinhVucLamGoiCungLinhVucTutDiem() throws Exception {
        var token = register(newEmail());
        var stranger = register(newEmail());
        aiReads("CATEGORY");
        decline(token, LICENSE, "Không làm phần mềm");

        assertThat(points(token)).containsEntry(DOCUMENTS, -4).containsEntry(NETWORK, 0);
        assertThat(why(token, DOCUMENTS)).containsExactly("từng bỏ 1 gói vì lĩnh vực Phần mềm");
        assertThat(points(stranger).values()).containsOnly(0);
        fetch("/api/v1/tenders/" + tenderId(DOCUMENTS) + "/match", token)
                .andExpect(jsonPath("$.data.reasons").isEmpty())
                .andExpect(jsonPath("$.data.preference.points").value(-4));
        verify(aiClient).readReason(eq("Không làm phần mềm"), any(ReasonTender.class));
    }

    @Test
    void boNoGoHoacGhiLyDoKhacThiDiemCuHetTacDung() throws Exception {
        var token = register(newEmail());
        aiReads("CATEGORY");
        decline(token, LICENSE, "Không làm phần mềm");
        mvc.perform(delete(noGo(LICENSE)).header("Authorization", token)).andExpect(status().isNoContent());
        assertThat(points(token).values()).containsOnly(0);

        decline(token, LICENSE, "Không làm phần mềm");
        assertThat(points(token)).containsEntry(DOCUMENTS, -4);
        aiReads("TEMPORARY");
        decline(token, LICENSE, "Tháng này kín việc");
        assertThat(points(token).values()).containsOnly(0);
        fetch(SIGNALS, token).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void xoaDieuHieuSaiThiDiemVeNhuCuVaCongTyKhacKhongXoaDuoc() throws Exception {
        var token = register(newEmail());
        var stranger = register(newEmail());
        aiReads("CATEGORY");
        decline(token, LICENSE, "Không làm phần mềm");
        String id = read(fetch(SIGNALS, token)
                .andExpect(jsonPath("$.data[0].meaning").value("Không muốn làm lĩnh vực Phần mềm"))
                .andExpect(jsonPath("$.data[0].quote").value("câu gốc"))
                .andExpect(jsonPath("$.data[0].aiMode").value("API")), "$.data[0].id");
        var url = SIGNALS + "/" + id;

        mvc.perform(delete(url).header("Authorization", stranger)).andExpect(status().isNotFound());
        assertThat(points(token)).containsEntry(DOCUMENTS, -4);
        mvc.perform(delete(url).header("Authorization", token)).andExpect(status().isNoContent());

        assertThat(points(token).values()).containsOnly(0);
        fetch(SIGNALS, token).andExpect(jsonPath("$.data.length()").value(0));
        fetch("/api/v1/no-go-tenders", token).andExpect(jsonPath("$.meta.total").value(1));
    }

    @Test
    void giaThapChiKeoGoiReHonVaGiaCaoChiKeoGoiDatHon() throws Exception {
        var token = register(newEmail());
        aiReads("PRICE_LOW");
        decline(token, LICENSE, "Giá thấp quá"); // 1,8 tỷ
        assertThat(points(token)).containsEntry(DOCUMENTS, -4).containsEntry(MONITORING, 0).containsEntry(NETWORK, 0);

        aiReads("PRICE_HIGH");
        decline(token, NETWORK, "Lớn quá sức"); // 3,2 tỷ
        assertThat(points(token)).containsEntry(SERVER_ROOM, -4).containsEntry(MONITORING, 0);
    }

    @Test
    void thamGiaThiCongDiemChoGoiGiong() throws Exception {
        var token = register(newEmail());
        var created = mvc.perform(post("/api/v1/tenders/" + tenderId(LICENSE) + "/bids").header("Authorization", token));
        var bid = "/api/v1/bids/" + read(created, "$.data.id");
        mvc.perform(json(patch(bid), "{\"status\":\"PREPARING\"}").header("Authorization", token))
                .andExpect(status().isOk());

        assertThat(points(token)).containsEntry(DOCUMENTS, 2).containsEntry(LICENSE, 0).containsEntry(NETWORK, 0);
        assertThat(why(token, DOCUMENTS)).containsExactly("từng tham gia 1 gói cùng lĩnh vực Phần mềm");
    }

    @Test
    void khongGhiLyDoThiKhongGoiAi() throws Exception {
        var token = register(newEmail());
        decline(token, LICENSE, "");
        verify(aiClient, never()).readReason(anyString(), any());
        assertThat(points(token).values()).containsOnly(0);
    }

    @Test
    void aiLoiHoacTraSaiMauThiNoGoVanConVaKhongDoiDiem() throws Exception {
        var token = register(newEmail());
        when(aiClient.readReason(anyString(), any())).thenThrow(new AiException("Dịch vụ AI đang gặp lỗi.", null));
        decline(token, LICENSE, "Xa quá");
        aiReads("KHONG_CO_LOAI_NAY");
        decline(token, NETWORK, "Xa quá");

        assertThat(jdbc.queryForList(
                "select status from decision_reading where company_id = ?", String.class, companyOf(token)))
                .containsOnly("FAILED");
        fetch("/api/v1/no-go-tenders", token).andExpect(jsonPath("$.meta.total").value(2));
        assertThat(points(token).values()).containsOnly(0);
    }

    @Test
    void khongTokenThiBiChan() throws Exception {
        mvc.perform(json(SIGNALS, "{}")).andExpect(status().isUnauthorized());
        mvc.perform(delete(SIGNALS + "/" + UUID.randomUUID())).andExpect(status().isUnauthorized());
    }

    private void aiReads(String... topics) {
        var signals = Arrays.stream(topics).map(topic -> new ReasonSignal(topic, "câu gốc")).toList();
        doReturn(new ReasonResult(AiMode.API, signals)).when(aiClient).readReason(anyString(), any());
    }

    /** Chờ job đọc xong, để test đọc điểm không chạy trước nó. */
    private void decline(String token, String code, String reason) throws Exception {
        mvc.perform(json(noGo(code), "{\"reason\":" + jsonText(reason) + "}").header("Authorization", token))
                .andExpect(status().isCreated());
        var deadline = System.nanoTime() + WAIT_CEILING.toNanos();
        while (pending(token) > 0) {
            if (System.nanoTime() > deadline) {
                throw new AssertionError("Job đọc lý do chưa xong");
            }
            Thread.sleep(20);
        }
    }

    private int pending(String token) throws Exception {
        return jdbc.queryForObject(
                "select count(*) from decision_reading where status = 'PENDING' and company_id = ?",
                Integer.class, companyOf(token));
    }

    private String noGo(String code) throws Exception {
        return "/api/v1/tenders/" + tenderId(code) + "/no-go";
    }

    /** Điểm cộng trừ theo mã gói. */
    private Map<String, Integer> points(String token) throws Exception {
        List<Map<String, Object>> rows = read(fetch(TENDERS + "?perPage=100", token), "$.data");
        return rows.stream().collect(Collectors.toMap(
                row -> (String) row.get("code"), row -> (Integer) ((Map<?, ?>) row.get("preference")).get("points")));
    }

    private List<String> why(String token, String code) throws Exception {
        List<List<String>> found = read(
                fetch(TENDERS + "?perPage=100", token), "$.data[?(@.code=='" + code + "')].preference.reasons");
        return found.getFirst();
    }
}
