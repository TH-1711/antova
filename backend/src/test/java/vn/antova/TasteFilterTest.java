package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Luật lọc cứng theo khẩu vị và lý do loại được lưu. */
class TasteFilterTest extends TasteTestSupport {

    @Test
    void chuaKhaiKhauViThiHoSoRongVaThayDuNamGoi() throws Exception {
        var token = register(newEmail());

        assertThat(profileOf(token))
                .containsEntry("categories", List.of())
                .containsEntry("provinces", List.of())
                .containsEntry("minPrice", null)
                .containsEntry("maxPrice", null);
        assertThat(codes(TENDERS, token)).containsExactlyElementsOf(ALL);
        list(REJECTED, token)
                .andExpect(jsonPath("$.meta.total").value(0))
                .andExpect(jsonPath("$.data.length()").value(0));
        assertThat(stored(token)).isEmpty();
    }

    @Test
    void chonMotLinhVucThiChiaHaiNhomKemLyDo() throws Exception {
        var token = register(newEmail());
        saved(token, profile(List.of("Phần mềm"), List.of(), null, null));

        assertThat(codes(TENDERS, token)).containsExactly(LICENSE, DOCUMENTS);
        var rejected = rejected(token);
        assertThat(rejected.keySet()).containsExactly(NETWORK, MONITORING, SERVER_ROOM);
        assertThat(rejected.get(NETWORK)).containsExactly(category("Thiết bị"));
        assertThat(rejected.get(MONITORING)).containsExactly(category("Dịch vụ"));
        assertThat(rejected.get(SERVER_ROOM)).containsExactly(category("Xây lắp"));
    }

    @Test
    void goiNhieuLyDoThiDungThuTuLinhVucDiaBanGia() throws Exception {
        var token = register(newEmail());
        saved(token, profile(List.of("Phần mềm"), List.of("Hà Nội"), 1_800_000_000L, 2_000_000_000L));

        assertThat(codes(TENDERS, token)).containsExactly(LICENSE);
        var rejected = rejected(token);
        assertThat(rejected.get(NETWORK))
                .containsExactly(category("Thiết bị"), province("Đà Nẵng"), priceHigh("2.000.000.000"));
        assertThat(rejected.get(DOCUMENTS))
                .containsExactly(province("Cần Thơ"), priceLow("1.800.000.000"));
    }

    @Test
    void giaDungBangMinHoacMaxThiKhongBiLoai() throws Exception {
        var token = register(newEmail());
        saved(token, priceRange(1_800_000_000L, 3_200_000_000L));

        assertThat(codes(TENDERS, token)).containsExactly(NETWORK, MONITORING, LICENSE);
        assertThat(rejected(token)).containsExactly(
                Map.entry(DOCUMENTS, List.of(priceLow("1.800.000.000"))),
                Map.entry(SERVER_ROOM, List.of(priceHigh("3.200.000.000"))));
    }

    @Test
    void lechMotDongNgoaiKhoangGiaThiBiLoai() throws Exception {
        var token = register(newEmail());
        saved(token, priceRange(1_800_000_001L, 3_199_999_999L));

        assertThat(codes(TENDERS, token)).containsExactly(MONITORING);
        var rejected = rejected(token);
        assertThat(rejected.get(LICENSE)).containsExactly(priceLow("1.800.000.001"));
        assertThat(rejected.get(NETWORK)).containsExactly(priceHigh("3.199.999.999"));
    }

    @Test
    void chiKhaiMotDauGiaThiDauKiaKhongGioiHan() throws Exception {
        var token = register(newEmail());

        saved(token, priceRange(2_450_000_000L, null));
        assertThat(codes(TENDERS, token)).containsExactly(NETWORK, MONITORING, SERVER_ROOM);
        assertThat(rejected(token).keySet()).containsExactly(LICENSE, DOCUMENTS);

        saved(token, priceRange(null, 2_450_000_000L));
        assertThat(codes(TENDERS, token)).containsExactly(MONITORING, LICENSE, DOCUMENTS);
        assertThat(rejected(token).keySet()).containsExactly(NETWORK, SERVER_ROOM);
    }

    @Test
    void minBangMaxThiChiGiuGoiDungGiaDo() throws Exception {
        var token = register(newEmail());
        saved(token, priceRange(2_450_000_000L, 2_450_000_000L));

        assertThat(codes(TENDERS, token)).containsExactly(MONITORING);
        assertThat(rejected(token).keySet()).containsExactly(NETWORK, LICENSE, DOCUMENTS, SERVER_ROOM);
    }

    @Test
    void giaOHaiCucHopLeVanLuuVaLocDung() throws Exception {
        var token = register(newEmail());

        saved(token, priceRange(0L, 999_999_999_999_999L));
        assertThat(((Number) profileOf(token).get("minPrice")).longValue()).isZero();
        assertThat(((Number) profileOf(token).get("maxPrice")).longValue()).isEqualTo(999_999_999_999_999L);
        assertThat(codes(TENDERS, token)).containsExactlyElementsOf(ALL);

        saved(token, priceRange(999_999_999_999_999L, null));
        assertThat(rejected(token).get(LICENSE)).containsExactly(priceLow("999.999.999.999.999"));

        saved(token, priceRange(null, 0L));
        assertThat(codes(TENDERS, token)).isEmpty();
        assertThat(rejected(token).get(LICENSE)).containsExactly(priceHigh("0"));
    }

    @Test
    void soSanhChuoiChinhXacNenKhacHoaThuongHayChiKhopMotPhanThiBiLoai() throws Exception {
        var token = register(newEmail());

        saved(token, profile(List.of("phần mềm", "Phần"), List.of(), null, null));
        assertThat(codes(TENDERS, token)).isEmpty();
        assertThat(rejected(token).keySet()).containsExactlyElementsOf(ALL);

        saved(token, profile(List.of(), List.of("Hồ Chí Minh"), null, null));
        assertThat(codes(TENDERS, token)).isEmpty();
        assertThat(rejected(token).get(MONITORING)).containsExactly(province("TP. Hồ Chí Minh"));
    }

    @Test
    void phanTuDuocCatKhoangTrangVaBoTrungGiuThuTu() throws Exception {
        var token = register(newEmail());
        var body = profile(
                List.of("  Phần mềm  ", "Dịch vụ", "Phần mềm", "Tư vấn, thiết kế"), List.of(), null, null);
        var cleaned = List.of("Phần mềm", "Dịch vụ", "Tư vấn, thiết kế");

        save(token, body).andExpect(status().isOk()).andExpect(jsonPath("$.data.categories.length()").value(3));

        assertThat(profileOf(token)).containsEntry("categories", cleaned).containsEntry("provinces", List.of());
        assertThat(codes(TENDERS, token)).containsExactly(MONITORING, LICENSE, DOCUMENTS);
        var row = jdbc.queryForMap(
                "select categories, provinces from taste_profile where company_id = ?", companyOf(token));
        assertThat(row).containsEntry("categories", String.join("\n", cleaned)).containsEntry("provinces", "");
    }

    @Test
    void bangLyDoLoaiKhopVoiDanhSachBiLoai() throws Exception {
        var token = register(newEmail());
        saved(token, profile(List.of("Phần mềm"), List.of("Hà Nội"), 1_500_000_000L, 3_000_000_000L));

        var listed = new ArrayList<String>();
        rejected(token).forEach((code, reasons) -> reasons.forEach(r -> listed.add(code + "|" + r)));

        assertThat(listed).isNotEmpty();
        assertThat(stored(token)).containsExactlyInAnyOrderElementsOf(listed);
    }

    @Test
    void luuLaiThiThayLyDoCuChuKhongNhanDoi() throws Exception {
        var token = register(newEmail());
        var software = profile(List.of("Phần mềm"), List.of(), null, null);

        saved(token, software);
        var first = stored(token);
        saved(token, software);
        assertThat(stored(token)).hasSize(3).containsExactlyInAnyOrderElementsOf(first);

        saved(token, profile(List.of("Phần mềm", "Thiết bị", "Dịch vụ"), List.of(), null, null));
        assertThat(stored(token)).containsExactly(SERVER_ROOM + "|" + category("Xây lắp"));
        var profiles = jdbc.queryForObject(
                "select count(*) from taste_profile where company_id = ?", Integer.class, companyOf(token));
        assertThat(profiles).isEqualTo(1);
    }

    @Test
    void luuKhauViRongThiHetLyDoLoai() throws Exception {
        var token = register(newEmail());
        saved(token, profile(List.of("Phần mềm"), List.of("Hà Nội"), 1L, 2L));
        assertThat(stored(token)).isNotEmpty();

        saved(token, profile(List.of(), List.of(), null, null));

        assertThat(codes(TENDERS, token)).containsExactlyElementsOf(ALL);
        assertThat(rejected(token)).isEmpty();
        assertThat(stored(token)).isEmpty();
    }
}
