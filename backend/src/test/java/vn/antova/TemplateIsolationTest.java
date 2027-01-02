package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Công ty B không thấy, không đụng và không nhận được gì từ mẫu kiểm của công ty A. */
class TemplateIsolationTest extends TemplateAlertSupport {

    @Test
    void congTyKhacKhongThayKhongSuaKhongDuyetMauCuaMinh() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var draft = metricTemplate(owner, SHARED_SOFTWARE_CASE, "Của A", REVENUE, ">=");

        templates(stranger).andExpect(jsonPath("$.meta.total").value(0));
        updateTemplate(stranger, draft, templateBody(null, "B sửa", SIMILAR, null, "<="))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        decide(stranger, draft, "{\"approved\":true}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        decide(stranger, draft, "{\"approved\":false}").andExpect(status().isNotFound());

        templates(owner)
                .andExpect(jsonPath("$.data[0].title").value("Của A"))
                .andExpect(jsonPath("$.data[0].status").value("DRAFT"));
        pack(owner, SOFTWARE).andExpect(jsonPath("$.data.version").value(0));
    }

    @Test
    void khongSoanDuocTuCaRiengCuaCongTyKhac() throws Exception {
        var privateCase = ownCase(register(newEmail()), "Ca kín của A", SOFTWARE);
        var stranger = register(newEmail());

        createTemplate(stranger, templateBody(privateCase, "Dò ca", REVENUE, null, ">="))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"))
                .andExpect(jsonPath("$.data").doesNotExist());
        templates(stranger).andExpect(jsonPath("$.meta.total").value(0));
    }

    @Test
    void goiLinhVucRiengTungCongTyKeCaMauSoanTuCaDungChung() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        approve(owner, metricTemplate(owner, SHARED_SOFTWARE_CASE, "Của A", REVENUE, ">="));

        pack(stranger, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(0))
                .andExpect(jsonPath("$.data.checks.length()").value(0));
        pack(stranger, SOFTWARE, 1).andExpect(status().isNotFound());

        approve(stranger, metricTemplate(stranger, SHARED_SOFTWARE_CASE, "Của B", REVENUE, ">="));

        pack(stranger, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.checks.length()").value(1))
                .andExpect(jsonPath("$.data.checks[0].title").value("Của B"));
        pack(owner, SOFTWARE)
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.checks.length()").value(1))
                .andExpect(jsonPath("$.data.checks[0].title").value("Của A"));
    }

    @Test
    void khongLayDuocCanhBaoGoiCuaCongTyKhac() throws Exception {
        var owner = register(newEmail());
        approve(owner, metricTemplate(owner, SHARED_SOFTWARE_CASE, "Của A", SIMILAR, ">="));
        confirmed(owner, similar(1));
        var bid = bidOf(owner);

        alerts(register(newEmail()), bid)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"))
                .andExpect(jsonPath("$.data").doesNotExist());
        coreNotCalled();
    }

    @Test
    void canhBaoKhongDungMauHayYeuCauCuaCongTyKhac() throws Exception {
        var owner = register(newEmail());
        approve(owner, metricTemplate(owner, SHARED_SOFTWARE_CASE, "Của A", SIMILAR, ">="));
        confirmed(owner, similar(1));
        var stranger = register(newEmail());
        var bid = bidOf(stranger);

        alerts(stranger, bid)
                .andExpect(jsonPath("$.data.emptyReason").value("no_checks"))
                .andExpect(jsonPath("$.data.unconfirmed").value(0));

        approve(stranger, metricTemplate(stranger, SHARED_SOFTWARE_CASE, "Của B", SIMILAR, ">="));
        alerts(stranger, bid)
                .andExpect(jsonPath("$.data.emptyReason").value("no_confirmed_requirements"))
                .andExpect(jsonPath("$.data.unconfirmed").value(0))
                .andExpect(jsonPath("$.data.alerts.length()").value(0));
        coreNotCalled();

        stubScore(sent -> "khong_dat");
        confirmed(stranger, similar(8));
        alerts(stranger, bid)
                .andExpect(jsonPath("$.data.alerts.length()").value(1))
                .andExpect(jsonPath("$.data.alerts[0].title").value("Của B"));
        assertThat(sentToCore()).extracting(n -> n.get("page").asInt()).isEqualTo(List.of(8));
    }
}
