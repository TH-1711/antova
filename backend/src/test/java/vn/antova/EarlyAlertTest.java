package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Nội dung báo sớm: đủ trường, thứ tự và việc cần chuẩn bị theo lĩnh vực. */
class EarlyAlertTest extends EarlyAlertTestSupport {

    @Test
    void traDuMoiTruongCuaKeHoach() throws Exception {
        var token = register(newEmail());
        var plan = plan("KH-01").month(monthsAhead(2));
        insert(plan);

        var row = alerts(token).get(0);

        assertThat(row.keySet()).containsExactlyInAnyOrder(
                "id", "planCode", "name", "investor", "category", "province", "estimatedPrice",
                "expectedMonth", "sourceUrl", "sample", "preparations");
        assertThat(row)
                .containsEntry("id", plan.id.toString())
                .containsEntry("planCode", "KH-01")
                .containsEntry("name", "Kế hoạch KH-01")
                .containsEntry("investor", "Chủ đầu tư KH-01")
                .containsEntry("category", SOFTWARE)
                .containsEntry("province", HANOI)
                .containsEntry("expectedMonth", monthsAhead(2).toString())
                .containsEntry("sourceUrl", null)
                .containsEntry("sample", true)
                .containsEntry("preparations", List.of());
        assertThat(((Number) row.get("estimatedPrice")).longValue()).isEqualTo(1_800_000_000L);
    }

    @Test
    void keHoachCoNguonThatThiTraDuongDanVaSampleFalse() throws Exception {
        var token = register(newEmail());
        insert(plan("KH-01").realFrom("https://example.com/kh/01"));

        assertThat(alerts(token).get(0))
                .containsEntry("sourceUrl", "https://example.com/kh/01")
                .containsEntry("sample", false);
    }

    @Test
    void sapTheoThangDuKienRoiMaKeHoach() throws Exception {
        var token = register(newEmail());
        insert(
                plan("KH-02").month(monthsAhead(2)),
                plan("KH-09").month(thisMonth()),
                plan("KH-01").month(monthsAhead(14)),
                plan("KH-05").month(monthsAhead(2)),
                plan("KH-03").month(thisMonth()));

        assertThat(planCodes(token)).containsExactly("KH-03", "KH-09", "KH-02", "KH-05", "KH-01");
    }

    @Test
    void viecCanChuanBiDungLinhVucVaTheoSortOrder() throws Exception {
        var token = register(newEmail());
        prepare(SOFTWARE, 30, "Chuẩn bị nhân sự", true);
        prepare(EQUIPMENT, 1, "Xin giấy ủy quyền hãng", true);
        prepare(SOFTWARE, 2, "Rà hợp đồng tương tự", false);
        prepare(SOFTWARE, 10, "Xin bảo lãnh dự thầu", true);
        insert(
                plan("KH-01"),
                plan("KH-02").category(EQUIPMENT),
                plan("KH-03").category(SERVICE),
                plan("KH-04"));

        var rows = alerts(token);

        var software = List.of(
                Map.of("task", "Rà hợp đồng tương tự", "sample", false),
                Map.of("task", "Xin bảo lãnh dự thầu", "sample", true),
                Map.of("task", "Chuẩn bị nhân sự", "sample", true));
        assertThat(rows).extracting(row -> row.get("planCode"))
                .containsExactly("KH-01", "KH-02", "KH-03", "KH-04");
        assertThat(rows).extracting(row -> row.get("preparations"))
                .containsExactly(
                        software,
                        List.of(Map.of("task", "Xin giấy ủy quyền hãng", "sample", true)),
                        List.of(),
                        software);
    }

    @Test
    void nhieuViecChuanBiKhongLamNhanDoiKeHoachKhiPhanTrang() throws Exception {
        var token = register(newEmail());
        for (int order = 1; order <= 3; order++) {
            prepare(SOFTWARE, order, "Việc " + order, true);
        }
        insert(plan("KH-01"), plan("KH-02"), plan("KH-03"));

        list(ALERTS, token, "perPage", "2")
                .andExpect(jsonPath("$.meta.total").value(3))
                .andExpect(jsonPath("$.meta.totalPages").value(2))
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].preparations.length()").value(3))
                .andExpect(jsonPath("$.data[1].preparations.length()").value(3));
    }

    @Test
    void chuaCoKeHoachNaoThiDataRong() throws Exception {
        var token = register(newEmail());

        list(ALERTS, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0))
                .andExpect(jsonPath("$.meta.page").value(1))
                .andExpect(jsonPath("$.meta.perPage").value(20))
                .andExpect(jsonPath("$.meta.total").value(0))
                .andExpect(jsonPath("$.meta.totalPages").value(0));
    }
}
