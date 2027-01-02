package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiException;

/** Khi nào cảnh báo rỗng, mẫu và yêu cầu nào được chạy, và lỗi của core. */
class TemplateAlertScopeTest extends TemplateAlertSupport {

    @Test
    void chiCoMauNhapTuChoiHoacLinhVucKhacThiKhongChay() throws Exception {
        var token = register(newEmail());
        metricTemplate(token, SHARED_SOFTWARE_CASE, "Còn nháp", SIMILAR, ">=");
        reject(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Từ chối", SIMILAR, ">="));
        approve(token, metricTemplate(token, SHARED_HARDWARE_CASE, "Lĩnh vực khác", SIMILAR, ">="));
        confirmed(token, similar(1));
        var bid = bidOf(token);

        empty(alerts(token, bid), "no_checks")
                .andExpect(jsonPath("$.data.category").value(SOFTWARE))
                .andExpect(jsonPath("$.data.packVersion").value(0));
        coreNotCalled();
    }

    @Test
    void chuaXacNhanThiKhongChamVaDemSoCauChuaXacNhan() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, ">="));
        var location = extract(token, similar(1), similar(2));
        var bid = bidOf(token);

        empty(alerts(token, bid), "no_confirmed_requirements").andExpect(jsonPath("$.data.unconfirmed").value(2));
        coreNotCalled();

        confirmPages(token, location, 2);
        stubScore(sent -> "khong_dat");
        alerts(token, bid)
                .andExpect(jsonPath("$.data.unconfirmed").value(1))
                .andExpect(jsonPath("$.data.alerts[0].requirements.length()").value(1))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].page").value(2));
        assertThat(sentToCore()).extracting(n -> n.get("page").asInt()).containsExactly(2);
    }

    @Test
    void chiDungLanTrichMoiNhat() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, ">="));
        confirmed(token, similar(1));
        extract(token, similar(2));
        var bid = bidOf(token);

        empty(alerts(token, bid), "no_confirmed_requirements").andExpect(jsonPath("$.data.unconfirmed").value(1));
        coreNotCalled();
    }

    @Test
    void khongYeuCauNaoKhopThiKhongCanhBaoVaKhongGoiCore() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu doanh thu", REVENUE, ">="));
        approve(token, groupTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu bảo hành", "bao_hanh"));
        confirmed(token, similar(1), requirement(2, null, null, null));
        var bid = bidOf(token);

        alerts(token, bid)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checked").value(0))
                .andExpect(jsonPath("$.data.emptyReason").value(nullValue()))
                .andExpect(jsonPath("$.data.alerts.length()").value(0));
        coreNotCalled();
    }

    @Test
    void chayTheoBanGoiMoiNhatCuaLinhVuc() throws Exception {
        var token = register(newEmail());
        var first = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu A", SIMILAR, ">=");
        var second = metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu B", SIMILAR, ">=");
        approve(token, first);
        confirmed(token, similar(1));
        var bid = bidOf(token);
        stubScore(sent -> "khong_dat");
        alerts(token, bid)
                .andExpect(jsonPath("$.data.packVersion").value(1))
                .andExpect(jsonPath("$.data.alerts.length()").value(1));

        approve(token, second);
        alerts(token, bid)
                .andExpect(jsonPath("$.data.packVersion").value(2))
                .andExpect(jsonPath("$.data.alerts.length()").value(2));

        reject(token, first);
        alerts(token, bid)
                .andExpect(jsonPath("$.data.packVersion").value(3))
                .andExpect(jsonPath("$.data.alerts.length()").value(1))
                .andExpect(jsonPath("$.data.alerts[0].templateId").value(second));

        reject(token, second);
        empty(alerts(token, bid), "no_checks").andExpect(jsonPath("$.data.packVersion").value(4));
    }

    @Test
    void xoaCaGocThiMauDaDuyetVanCanhBao() throws Exception {
        var token = register(newEmail());
        var caseId = ownCase(token, "Ca sẽ xóa", SOFTWARE);
        approve(token, metricTemplate(token, caseId, "Mẫu", SIMILAR, ">="));
        mvc.perform(delete(LOSS_CASES + "/" + caseId).header("Authorization", token))
                .andExpect(status().isNoContent());
        confirmed(token, similar(1));
        var bid = bidOf(token);
        stubScore(sent -> "khong_dat");

        alerts(token, bid)
                .andExpect(jsonPath("$.data.alerts.length()").value(1))
                .andExpect(jsonPath("$.data.alerts[0].lossCaseTitle").value("Ca sẽ xóa"));
    }

    @Test
    void aiLoiThiTra502VaKhongDoiDuLieu() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, ">="));
        var location = extract(token, similar(1));
        confirmPages(token, location, 1);
        var bid = bidOf(token);
        var extraction = body(fetch(location, token));
        var savedScore = body(fetch("/api/v1/bids/" + bid + "/score", token));
        doThrow(new AiException("Chưa kết nối được dịch vụ AI.", null))
                .when(aiClient).score(anyString(), anyList(), anyList());

        alerts(token, bid)
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.error.code").value("ai_unavailable"));

        assertThat(body(fetch(location, token))).isEqualTo(extraction);
        assertThat(body(fetch("/api/v1/bids/" + bid + "/score", token))).isEqualTo(savedScore);
        pack(token, SOFTWARE).andExpect(jsonPath("$.data.version").value(1));
    }

    @Test
    void goiKhongCoThiKhongTimThay() throws Exception {
        var token = register(newEmail());
        alerts(token, UUID.randomUUID().toString())
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
    }

    private static String body(ResultActions result) throws Exception {
        return result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static ResultActions empty(ResultActions result, String reason) throws Exception {
        return result
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.emptyReason").value(reason))
                .andExpect(jsonPath("$.data.checked").value(0))
                .andExpect(jsonPath("$.data.alerts.length()").value(0));
    }
}
