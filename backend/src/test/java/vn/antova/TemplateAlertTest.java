package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** GET /api/v1/dossiers/{bidId}/alerts: mẫu đã duyệt chạy bằng core chấm, câu không đạt thì cảnh báo. */
class TemplateAlertTest extends TemplateAlertSupport {

    @Test
    void khongDatThiCanhBaoKemCaGocVaCauTrich() throws Exception {
        var token = register(newEmail());
        var caseId = ownCase(token, "Ca hợp đồng", SOFTWARE);
        var template = metricTemplate(token, caseId, "Kiểm hợp đồng", SIMILAR, ">=");
        approve(token, template);
        var location = extract(token, similar(4));
        confirmPages(token, location, 4);
        var requirement = requirementId(location, 4, token);
        var bid = bidOf(token);
        stubScore(sent -> "khong_dat");

        alerts(token, bid)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bidId").value(bid))
                .andExpect(jsonPath("$.data.category").value(SOFTWARE))
                .andExpect(jsonPath("$.data.packVersion").value(1))
                .andExpect(jsonPath("$.data.checked").value(1))
                .andExpect(jsonPath("$.data.unconfirmed").value(0))
                .andExpect(jsonPath("$.data.emptyReason").value(nullValue()))
                .andExpect(jsonPath("$.data.alerts.length()").value(1))
                .andExpect(jsonPath("$.data.alerts[0].templateId").value(template))
                .andExpect(jsonPath("$.data.alerts[0].title").value("Kiểm hợp đồng"))
                .andExpect(jsonPath("$.data.alerts[0].metric").value(SIMILAR))
                .andExpect(jsonPath("$.data.alerts[0].requirementGroup").value(nullValue()))
                .andExpect(jsonPath("$.data.alerts[0].op").value(">="))
                .andExpect(jsonPath("$.data.alerts[0].status").value("khong_dat"))
                .andExpect(jsonPath("$.data.alerts[0].lossCaseId").value(caseId))
                .andExpect(jsonPath("$.data.alerts[0].lossCaseTitle").value("Ca hợp đồng"))
                .andExpect(jsonPath("$.data.alerts[0].requirements.length()").value(1))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].id").value(requirement))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].name").value("Yêu cầu 4"))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].page").value(4))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].quote").value("Câu trích 4"))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].status").value("khong_dat"))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].severity").value("gay_loai"))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].reason").value("Lý do 4"));
    }

    @Test
    void chuaRoCungTaoCanhBaoConDatThiKhong() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, ">="));
        confirmed(token, similar(1));
        var bid = bidOf(token);

        stubScore(sent -> "chua_ro");
        alerts(token, bid)
                .andExpect(jsonPath("$.data.alerts[0].status").value("chua_ro"))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].status").value("chua_ro"));

        stubScore(sent -> "dat");
        alerts(token, bid)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.checked").value(1))
                .andExpect(jsonPath("$.data.emptyReason").value(nullValue()))
                .andExpect(jsonPath("$.data.alerts.length()").value(0));
    }

    @Test
    void motCanhBaoChoMoiMauGomCacCauKhongDat() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, ">="));
        confirmed(token, similar(1), similar(2), similar(3));
        var bid = bidOf(token);
        stubScore(sent -> switch (sent.get("page").asInt()) {
            case 1 -> "dat";
            case 2 -> "chua_ro";
            default -> "khong_dat";
        });

        alerts(token, bid)
                .andExpect(jsonPath("$.data.checked").value(1))
                .andExpect(jsonPath("$.data.alerts.length()").value(1))
                .andExpect(jsonPath("$.data.alerts[0].status").value("khong_dat"))
                .andExpect(jsonPath("$.data.alerts[0].requirements.length()").value(2))
                .andExpect(jsonPath("$.data.alerts[0].requirements[*].page", containsInAnyOrder(2, 3)));
    }

    @Test
    void guiCorePhepSoSanhCuaMauVaNguongCuaYeuCau() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Trần", SIMILAR, "<="));
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Sàn", SIMILAR, ">="));
        confirmed(token, similar(7));
        var bid = bidOf(token);
        stubScore(sent -> text(sent, "op") == null ? "chua_ro" : "dat");

        // Yêu cầu ghi ">=" còn mẫu "Trần" ghi "<=": so theo mẫu có thể ra đạt sai, nên phải cảnh báo.
        alerts(token, bid)
                .andExpect(jsonPath("$.data.checked").value(2))
                .andExpect(jsonPath("$.data.alerts.length()").value(1))
                .andExpect(jsonPath("$.data.alerts[0].title").value("Trần"))
                .andExpect(jsonPath("$.data.alerts[0].op").value("<="))
                .andExpect(jsonPath("$.data.alerts[0].status").value("chua_ro"))
                .andExpect(jsonPath("$.data.alerts[0].requirements[0].reason",
                        startsWith("HSMT yêu cầu chiều ngược với phép so của mẫu, cần đọc lại.")));

        var sent = sentToCore();
        assertThat(sent).extracting(n -> text(n, "op")).containsExactlyInAnyOrder(null, ">=");
        assertThat(sent).extracting(n -> text(n, "id")).doesNotContainNull().doesNotHaveDuplicates();
        assertThat(sent).allSatisfy(n -> {
            assertThat(n.get("id").isString()).isTrue();
            assertThat(text(n, "metric")).isEqualTo(SIMILAR);
            assertThat(number(n, "value")).isEqualByComparingTo("900000000");
            assertThat(text(n, "unit")).isEqualTo("VND");
            assertThat(n.get("page").asInt()).isEqualTo(7);
            assertThat(text(n, "severity")).isEqualTo("Gây loại");
        });
    }

    @Test
    void mauNhomKhopCungNhomVaKhongGuiNguong() throws Exception {
        var token = register(newEmail());
        approve(token, groupTemplate(token, SHARED_SOFTWARE_CASE, "Kiểm nhân sự", "nhan_su"));
        confirmed(token, requirement(1, "key_personnel_count", "3", "nhan_su"), similar(2),
                requirement(3, null, null, "nhan_su"));
        var bid = bidOf(token);
        stubScore(sent -> "chua_ro");

        alerts(token, bid)
                .andExpect(jsonPath("$.data.checked").value(1))
                .andExpect(jsonPath("$.data.alerts[0].requirementGroup").value("nhan_su"))
                .andExpect(jsonPath("$.data.alerts[0].metric").value(nullValue()))
                .andExpect(jsonPath("$.data.alerts[0].op").value(nullValue()))
                .andExpect(jsonPath("$.data.alerts[0].requirements[*].page", containsInAnyOrder(1, 3)));

        assertThat(sentToCore()).hasSize(2).allSatisfy(n -> {
            assertThat(text(n, "metric")).isNull();
            assertThat(text(n, "op")).isNull();
            assertThat(number(n, "value")).isNull();
        });
    }

    @Test
    void nguoiDungSuaDieuKienThiKhongGuiNguongCu() throws Exception {
        var token = register(newEmail());
        approve(token, metricTemplate(token, SHARED_SOFTWARE_CASE, "Mẫu", SIMILAR, ">="));
        var location = extract(token, similar(1));
        var id = requirementId(location, 1, token);
        reviewRequirement(id, "{\"condition\":\">= 2.000.000.000 VND\",\"confirmed\":true}", token)
                .andExpect(status().isOk());
        var bid = bidOf(token);
        stubScore(sent -> "chua_ro");

        alerts(token, bid).andExpect(jsonPath("$.data.alerts[0].status").value("chua_ro"));

        assertThat(sentToCore()).singleElement().satisfies(n -> {
            assertThat(text(n, "metric")).isEqualTo(SIMILAR);
            assertThat(text(n, "op")).isEqualTo(">=");
            assertThat(number(n, "value")).isNull();
            assertThat(text(n, "unit")).isNull();
        });
    }
}
