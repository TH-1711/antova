package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.dto.ScoreResponse;
import vn.antova.aihub.logic.RevenueLogic;
import vn.antova.aihub.logic.ScoreLogic;
import vn.antova.aihub.logic.ThresholdLogic;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.CapabilityResponse;

/** Quy tắc chấm hồ sơ. Test thuần, không bật Spring. */
class ScoreLogicTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);
    private static final String CONDITION = ">= 900.000.000 VND";
    private static final String FATAL = "Gây loại";

    private final ScoreLogic logic = new ScoreLogic(new ThresholdLogic(), new RevenueLogic());

    @Test
    void hopDongLonNhatDuNguongThiDat() {
        var result = grade(contract(CONDITION), item("CONTRACT", "A", 1_000_000_000L), item("CONTRACT", "B", 5L));

        assertThat(result.status()).isEqualTo("dat");
        assertThat(result.severity()).isNull();
        assertThat(result.missingDocs()).isEmpty();
        assertThat(result.page()).isEqualTo(7);
    }

    @Test
    void hopDongThieuNguongThiNoiThieuBaoNhieu() {
        var result = grade(contract(CONDITION), item("CONTRACT", "A", 700_000_000L), item("CONTRACT", "B", 5L));

        assertThat(result.status()).isEqualTo("khong_dat");
        assertThat(result.severity()).isEqualTo("gay_loai");
        assertThat(result.reason()).contains("700.000.000 đồng").contains("thiếu 200.000.000 đồng");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        ">= 900.000.000 VND|900000000", "≥900000000 đồng|900000000", ">= 900 triệu đồng|900000000",
        ">= 1,5 tỷ đồng|1500000000", "≥ 1.500 Tỷ Đồng|1500000000000"})
    void docDuocMotNguongTien(String condition, long threshold) {
        assertThat(grade(contract(condition), item("CONTRACT", "A", threshold)).status()).isEqualTo("dat");
        assertThat(grade(contract(condition), item("CONTRACT", "A", threshold - 1)).reason())
                .contains("thiếu 1 đồng");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        ">= 150 ngày", ">= 3 năm", ">= 5 người", ">= 1 VND và >= 2 VND", ">= 1 VND, <= 5 VND", "Có hợp đồng tương tự",
        "<= 900.000.000 VND", "> 1 VND", "900.000.000 VND", ">= 900", ">= 0 VND", ">= 900,000 VND",
        ">= 900,000,000 VND", ">= 1.5 tỷ đồng", ">= 1 tỷ đồng/năm", ""})
    void dieuKienKhongChacThiChuaRo(String condition) {
        var result = grade(contract(condition), item("CONTRACT", "A", Long.MAX_VALUE));

        assertThat(result.status()).isEqualTo("chua_ro");
        assertThat(result.severity()).isEqualTo("gay_loai");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "Doanh thu từ hợp đồng", "Vốn lưu động", "Bảo đảm thực hiện hợp đồng", "Bảo lãnh hợp đồng",
        "Đảm bảo thực hiện hợp đồng", "Vốn lưu động để thực hiện hợp đồng",
        "Nguồn lực tài chính thực hiện hợp đồng", "Bảo hiểm hợp đồng", "Đảm bảo hợp đồng tương tự",
        "Vốn để thực hiện hợp đồng tương tự", "Nguồn lực tài chính cho hợp đồng tương tự",
        "Bảo hiểm hợp đồng tương tự", "Hợp đồng tương tự và vốn lưu động",
        "Doanh thu hợp đồng tương tự", "Lợi nhuận trên doanh thu", "Vốn lưu động so với doanh thu",
        "Thuế đã nộp theo doanh thu", "Doanh thu từ hoạt động xây dựng", "Bảo đảm doanh thu"})
    void khongBietSoVoiNhomNaoThiChuaRo(String name) {
        var result = grade(requirement(name, CONDITION, FATAL, true),
                item("CONTRACT", "A", Long.MAX_VALUE), item("FINANCE", "Doanh thu", Long.MAX_VALUE));

        assertThat(result.status()).isEqualTo("chua_ro");
    }

    @Test
    void doanhThuChiSoKhiCoDungMotMuc() {
        var revenue = requirement("Doanh thu năm", CONDITION, FATAL, true);
        var enough = item("FINANCE", "DOANH THU 2025", 900_000_000L);

        assertThat(grade(revenue, enough, item("FINANCE", "Vốn chủ sở hữu", 1L)).status()).isEqualTo("dat");
        assertThat(grade(revenue, item("FINANCE", "Doanh thu", 1L)).status()).isEqualTo("khong_dat");
        assertThat(grade(revenue, enough, item("FINANCE", "Doanh thu 2024", 1L)).status()).isEqualTo("chua_ro");
        // Mục hết hạn hoặc không có số tiền thì không tính, nên vẫn còn đúng một mục.
        assertThat(grade(revenue, enough, item("FINANCE", "Doanh thu 2024", null)).status()).isEqualTo("dat");
    }

    @ParameterizedTest
    @CsvSource({
        "Doanh thu bình quân,Doanh thu 2025,chua_ro", "Doanh thu trung bình,Doanh thu bình quân 3 năm,dat",
        "Doanh thu bình quân hằng năm (không bao gồm thuế VAT),Doanh thu bình quân,dat",
        "[Mẫu] Yêu cầu về doanh thu tối thiểu trong 3 năm gần nhất,Doanh thu 2025,chua_ro",
        "Doanh thu năm 2025,Doanh thu 2024,chua_ro", "Doanh thu năm 2025,Doanh thu 2025,dat"})
    void doanhThuPhaiCungCachTinhVaCungNam(String name, String itemName, String status) {
        var revenue = requirement(name, CONDITION, FATAL, true);

        assertThat(grade(revenue, item("FINANCE", itemName, 900_000_000L)).status()).isEqualTo(status);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "[Mẫu] Giá trị hợp đồng tương tự", "Kinh nghiệm thực hiện hợp đồng tương tự", "Hợp đồng tương tự tối thiểu"})
    void tenHopDongTuongTuThuongGapThiVanChamDuoc(String name) {
        var result = grade(requirement(name, CONDITION, FATAL, true), item("CONTRACT", "A", 900_000_000L));

        assertThat(result.status()).isEqualTo("dat");
    }

    @Test
    void khongCoMucDeSoThiChuaRoVaNoiThieuGiay() {
        var wrongKind = item("DOCUMENT", "Hợp đồng", 900_000_000L);
        var revenue = requirement("Doanh thu", CONDITION, FATAL, true);

        assertThat(grade(contract(CONDITION), wrongKind).status()).isEqualTo("chua_ro");
        assertThat(grade(contract(CONDITION), wrongKind).missingDocs()).containsExactly("bien_ban_nghiem_thu");
        assertThat(grade(revenue, wrongKind).missingDocs()).containsExactly("giay_to_chung_minh");
    }

    @Test
    void mucHetHanBiBoQuaConDungNgayHetHanThiVanTinh() {
        assertThat(grade(contract(CONDITION), expiring(TODAY)).status()).isEqualTo("dat");
        assertThat(grade(contract(CONDITION), expiring(TODAY.minusDays(1))).status()).isEqualTo("chua_ro");
    }

    @Test
    void chuDungDauToHopVanNhanRa() {
        var name = Normalizer.normalize("Hợp đồng tương tự", Normalizer.Form.NFD);
        var condition = Normalizer.normalize(">= 900\u00A0triệu đồng", Normalizer.Form.NFD);
        var result = grade(requirement(name, condition, FATAL, true), item("CONTRACT", "A", 900_000_000L));

        assertThat(result.status()).isEqualTo("dat");
    }

    @ParameterizedTest
    @CsvSource({
        "Gây loại,gay_loai,chua_nop_duoc", "Cần làm rõ,can_doc_lai,can_bo_sung", "Trừ điểm,,can_bo_sung"})
    void mucDoVaKetLuanKhiChuaDat(String severity, String expected, String conclusion) {
        for (var condition : List.of(CONDITION, ">= 150 ngày")) {
            var score = score(List.of(requirement("Hợp đồng tương tự", condition, severity, true)), item("CONTRACT", "A", 1L));

            assertThat(score.results().getFirst().severity()).isEqualTo(expected);
            assertThat(score.conclusion()).isEqualTo(conclusion);
        }
    }

    @Test
    void chiSanSangKhiMoiYeuCauCuaLanTrichDeuDat() {
        var passed = contract(CONDITION);
        var enough = List.of(item("CONTRACT", "A", 900_000_000L));
        var unconfirmed = requirement("Hợp đồng tương tự", CONDITION, FATAL, false);
        var notSent = contract(CONDITION);

        assertThat(score(List.of(passed), enough.getFirst()).conclusion()).isEqualTo("san_sang_duyet");
        for (var other : List.of(unconfirmed, notSent)) {
            var score = logic.score(UUID.randomUUID(), List.of(passed.id()), List.of(passed, other), enough, TODAY);
            assertThat(score.conclusion()).isEqualTo("can_bo_sung");
        }
    }

    @Test
    void yeuCauLaHoacChuaXacNhanThiTuChoi() {
        var unconfirmed = requirement("Hợp đồng tương tự", CONDITION, FATAL, false);

        assertThatThrownBy(() -> score(List.of(unconfirmed)))
                .isInstanceOfSatisfying(ApiException.class,
                        e -> assertThat(e.code()).isEqualTo("requirement_not_confirmed"));
        assertThatThrownBy(() -> logic.score(
                        UUID.randomUUID(), List.of(UUID.randomUUID()), List.of(unconfirmed), List.of(), TODAY))
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.code()).isEqualTo("not_found"));
    }

    private ScoreResponse.Result grade(RequirementResponse requirement, CapabilityResponse... items) {
        return score(List.of(requirement), items).results().getFirst();
    }

    private ScoreResponse score(List<RequirementResponse> requirements, CapabilityResponse... items) {
        var ids = requirements.stream().map(RequirementResponse::id).toList();
        return logic.score(UUID.randomUUID(), ids, requirements, List.of(items), TODAY);
    }

    private static RequirementResponse contract(String condition) {
        return requirement("Giá trị hợp đồng tương tự", condition, FATAL, true);
    }

    private static RequirementResponse requirement(String name, String condition, String severity, boolean confirmed) {
        return new RequirementResponse(
                UUID.randomUUID(), name, condition, 7, "Câu trích", severity, null, confirmed, false, null, null, null);
    }

    private static CapabilityResponse item(String kind, String name, Long amount) {
        var value = amount == null ? null : BigDecimal.valueOf(amount);
        return new CapabilityResponse(UUID.randomUUID(), kind, name, "", value, null);
    }

    private static CapabilityResponse expiring(LocalDate day) {
        return new CapabilityResponse(
                UUID.randomUUID(), "CONTRACT", "A", "", BigDecimal.valueOf(900_000_000L), day);
    }
}
