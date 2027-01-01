package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Ba điều kiện để một kế hoạch được báo: khớp khẩu vị, từ tháng này trở đi, chưa mời thầu. */
class EarlyAlertFilterTest extends EarlyAlertTestSupport {

    @Test
    void chiTraKeHoachKhopCaLinhVucDiaBanVaGia() throws Exception {
        var token = register(newEmail());
        saved(token, profile(
                List.of(SOFTWARE, SERVICE), List.of(HANOI, DANANG), 1_000_000_000L, 2_000_000_000L));
        insert(
                plan("KH-01"),
                plan("KH-02").category(SERVICE).province(DANANG),
                plan("KH-03").category(EQUIPMENT),
                plan("KH-04").province("Cần Thơ"),
                plan("KH-05").price(900_000_000L),
                plan("KH-06").price(3_000_000_000L));

        assertThat(planCodes(token)).containsExactly("KH-01", "KH-02");
        list(ALERTS, token).andExpect(jsonPath("$.meta.total").value(2));
    }

    @Test
    void giaDungBangMocThiKhopConLechMotDongThiKhong() throws Exception {
        var token = register(newEmail());
        saved(token, priceRange(1_000_000_000L, 2_000_000_000L));
        insert(
                plan("KH-01").price(999_999_999L),
                plan("KH-02").price(1_000_000_000L),
                plan("KH-03").price(2_000_000_000L),
                plan("KH-04").price(2_000_000_001L));

        assertThat(planCodes(token)).containsExactly("KH-02", "KH-03");
    }

    @Test
    void chiKhaiMotDauGiaThiDauKiaKhongGioiHan() throws Exception {
        var token = register(newEmail());
        insert(plan("KH-01").price(1L), plan("KH-02").price(999_000_000_000_000L));

        saved(token, priceRange(2L, null));
        assertThat(planCodes(token)).containsExactly("KH-02");

        saved(token, priceRange(null, 2L));
        assertThat(planCodes(token)).containsExactly("KH-01");
    }

    @Test
    void chuaKhaiHoacLuuKhauViRongThiMoiKeHoachDeuKhop() throws Exception {
        var token = register(newEmail());
        insert(
                plan("KH-01").category(EQUIPMENT).province(DANANG).price(0L),
                plan("KH-02").category("Xây lắp").province("Huế").price(999_000_000_000_000L));

        assertThat(planCodes(token)).containsExactly("KH-01", "KH-02");

        saved(token, profile(List.of(), List.of(), null, null));
        assertThat(planCodes(token)).containsExactly("KH-01", "KH-02");
    }

    @Test
    void soSanhLinhVucVaDiaBanChinhXacNhuLocGoiThau() throws Exception {
        var token = register(newEmail());
        insert(plan("KH-01"));

        saved(token, profile(List.of("phần mềm", "Phần"), List.of(), null, null));
        assertThat(planCodes(token)).isEmpty();

        saved(token, profile(List.of(), List.of("Hà"), null, null));
        assertThat(planCodes(token)).isEmpty();
    }

    @Test
    void thangNayTroDiThiHienConThangTruocThiAn() throws Exception {
        var token = register(newEmail());
        insert(
                plan("KH-01").month(monthsAhead(-1)),
                plan("KH-02").month(thisMonth().minusDays(1)),
                plan("KH-03").month(thisMonth()),
                plan("KH-04").month(monthsAhead(1).minusDays(1)),
                plan("KH-05").month(monthsAhead(1)),
                plan("KH-06").month(monthsAhead(-12)));

        assertThat(planCodes(token)).containsExactly("KH-03", "KH-04", "KH-05");
        list(ALERTS, token).andExpect(jsonPath("$.meta.total").value(3));
    }

    @Test
    void keHoachDaCoThongBaoMoiThauThiAn() throws Exception {
        var token = register(newEmail());
        insert(plan("KH-01").tender(TENDER_ID), plan("KH-02"));

        assertThat(planCodes(token)).containsExactly("KH-02");
        list(ALERTS, token).andExpect(jsonPath("$.meta.total").value(1));
    }

    @Test
    void khongKeHoachNaoKhopThiDataRongTotalBangKhong() throws Exception {
        var token = register(newEmail());
        saved(token, profile(List.of("Không có"), List.of(), null, null));
        insert(plan("KH-01"), plan("KH-02").category(EQUIPMENT));

        list(ALERTS, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(0))
                .andExpect(jsonPath("$.meta.total").value(0))
                .andExpect(jsonPath("$.meta.totalPages").value(0));
    }
}
