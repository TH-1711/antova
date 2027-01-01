package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Hai danh sách gói (phù hợp, bị loại) và so một gói với khẩu vị. */
class TasteListTest extends TasteTestSupport {

    /** Giữ MONITORING và LICENSE, loại NETWORK, DOCUMENTS, SERVER_ROOM. */
    private static final String TWO_CITIES =
            profile(List.of(), List.of("Hà Nội", "TP. Hồ Chí Minh"), null, null);

    @Test
    void timKiemVaLocLinhVucApDungChoCaHaiNhom() throws Exception {
        var token = register(newEmail());
        saved(token, TWO_CITIES);

        assertThat(codes(TENDERS, token, "q", "IB2500124")).containsExactly(MONITORING);
        assertThat(codes(REJECTED, token, "q", "IB2500124")).containsExactly(DOCUMENTS);
        assertThat(codes(TENDERS, token, "category", "Phần mềm")).containsExactly(LICENSE);
        assertThat(codes(REJECTED, token, "category", "Phần mềm")).containsExactly(DOCUMENTS);
        assertThat(codes(TENDERS, token, "q", "mẫu")).isEmpty();
        assertThat(codes(REJECTED, token, "q", "MẪU")).containsExactly(DOCUMENTS, SERVER_ROOM);
        assertThat(codes(TENDERS, token, "q", "IB2500124", "category", "Phần mềm")).isEmpty();
        assertThat(codes(REJECTED, token, "q", "IB2500124", "category", "Phần mềm"))
                .containsExactly(DOCUMENTS);
        assertThat(codes(REJECTED, token, "q", "%")).isEmpty();
        assertThat(codes(REJECTED, token, "q", "_")).isEmpty();
    }

    @Test
    void phanTrangCaHaiNhomGiuThuTuHanDongThau() throws Exception {
        var token = register(newEmail());
        saved(token, TWO_CITIES);

        assertPages(TENDERS, token, List.of(MONITORING, LICENSE));
        assertPages(REJECTED, token, List.of(NETWORK, DOCUMENTS, SERVER_ROOM));
    }

    private void assertPages(String url, String token, List<String> expected) throws Exception {
        var size = expected.size();
        for (int page = 1; page <= size; page++) {
            list(url, token, "perPage", "1", "page", String.valueOf(page))
                    .andExpect(jsonPath("$.meta.page").value(page))
                    .andExpect(jsonPath("$.meta.perPage").value(1))
                    .andExpect(jsonPath("$.meta.total").value(size))
                    .andExpect(jsonPath("$.meta.totalPages").value(size))
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].code").value(expected.get(page - 1)));
        }
        list(url, token, "perPage", "1", "page", String.valueOf(size + 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meta.total").value(size))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void thamSoNgoaiGioiHanThiBaoLoiNhuDanhSachGoi() throws Exception {
        var token = register(newEmail());
        for (var url : List.of(TENDERS, REJECTED)) {
            list(url, token, "perPage", "101").andExpect(status().isBadRequest());
            list(url, token, "perPage", "0").andExpect(status().isBadRequest());
            list(url, token, "page", "0").andExpect(status().isBadRequest());
            list(url, token, "q", "a".repeat(201)).andExpect(status().isBadRequest());
            list(url, token, "category", "a".repeat(51)).andExpect(status().isBadRequest());
        }
    }

    /** Lọc viết ở hai nơi (truy vấn và Java) nên thử nhiều khẩu vị để bắt chỗ lệch nhau. */
    @Test
    void haiNhomKhongGiaoNhauCongLaiDuNamGoiVaKhopVoiMatch() throws Exception {
        var token = register(newEmail());
        var profiles = List.of(
                TWO_CITIES,
                profile(List.of("Phần mềm"), List.of(), null, null),
                priceRange(1_800_000_000L, 3_200_000_000L),
                priceRange(2_000_000_000L, null),
                priceRange(null, 2_000_000_000L),
                profile(List.of("Dịch vụ", "Xây lắp"), List.of("Hải Phòng"), 1L, 4_100_000_000L),
                profile(List.of("Không có"), List.of("Không có"), 1L, 2L));
        for (var body : profiles) {
            saved(token, body);
            var matched = codes(TENDERS, token);
            var rejected = rejected(token);
            var union = new ArrayList<>(matched);
            union.addAll(rejected.keySet());

            assertThat(union).as(body).containsExactlyInAnyOrderElementsOf(ALL);
            for (var code : ALL) {
                assertThat(match(token, tenderId(code))).as(body + " " + code)
                        .containsExactlyElementsOf(rejected.getOrDefault(code, List.of()));
            }
        }
    }

    @Test
    void goiBiLoaiTraDuThongTinCuaGoi() throws Exception {
        var token = register(newEmail());
        saved(token, TWO_CITIES);

        List<Map<String, Object>> rows = read(list(REJECTED, token), "$.data");
        var row = rows.get(0);
        Map<String, Object> detail = read(fetch(TENDERS + "/" + row.get("id"), token), "$.data");

        assertThat(row.keySet()).containsExactlyInAnyOrder(
                "id", "code", "name", "investor", "category", "province", "estimatedPrice", "closingAt",
                "reasons");
        assertThat(row).containsAllEntriesOf(detail);
    }

    @Test
    void matchTraLyDoCuaMotGoiVaRongKhiHop() throws Exception {
        var token = register(newEmail());
        assertThat(match(token, TENDER_ID.toString())).isEmpty();

        saved(token, profile(List.of(), List.of("Hà Nội"), 1_500_000_000L, null));

        assertThat(match(token, TENDER_ID.toString())).isEmpty();
        assertThat(match(token, tenderId(DOCUMENTS)))
                .containsExactly(province("Cần Thơ"), priceLow("1.500.000.000"));
        fetch(TENDERS + "/" + tenderId(DOCUMENTS), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.code").value(DOCUMENTS));
    }

    @Test
    void matchGoiKhongTonTaiThi404ConIdSaiDangThi400() throws Exception {
        var token = register(newEmail());

        fetch(TENDERS + "/" + UUID.randomUUID() + "/match", token)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("not_found"));
        fetch(TENDERS + "/abc/match", token).andExpect(status().isBadRequest());
    }

    /** Gói tạm được xóa ngay vì database dùng chung với các test khác. */
    @Test
    void goiNapSauKhiLuuKhauViVanBiLocVaCoLyDo() throws Exception {
        var token = register(newEmail());
        saved(token, profile(List.of("Phần mềm"), List.of(), null, null));
        var id = UUID.randomUUID();
        jdbc.update(
                "insert into tender (id, code, name, investor, category, province, estimated_price, closing_at)"
                        + " values (?, 'IB-TAM', 'Gói tạm', 'Bên mời thầu', 'Tư vấn', 'Huế', 1000000,"
                        + " timestamp with time zone '2027-01-05 00:00:00+00')",
                id);
        try {
            assertThat(codes(TENDERS, token)).containsExactly(LICENSE, DOCUMENTS);
            assertThat(rejected(token).get("IB-TAM")).containsExactly(category("Tư vấn"));
            assertThat(match(token, id.toString())).containsExactly(category("Tư vấn"));
        } finally {
            jdbc.update("delete from tender_rejection where tender_id = ?", id);
            jdbc.update("delete from tender where id = ?", id);
        }
    }
}
