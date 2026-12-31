package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import vn.antova.aihub.dto.RequirementResponse;
import vn.antova.aihub.dto.ScoreResponse;
import vn.antova.aihub.logic.RevenueLogic;
import vn.antova.aihub.logic.ScoreLogic;
import vn.antova.aihub.logic.ThresholdLogic;
import vn.antova.company.dto.CapabilityResponse;

/** So doanh thu: chỉ chấm khi yêu cầu và mục năng lực chắc chắn nói cùng một con số. Không bật Spring. */
class ScoreRevenueTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);

    private final ScoreLogic logic = new ScoreLogic(new ThresholdLogic(), new RevenueLogic());

    /** Cột: tên yêu cầu, câu trích, tên mục. Mục 1 tỷ, ngưỡng 900 triệu, nên đoán bừa sẽ ra đạt. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Doanh thu hằng năm|Câu trích|Tổng doanh thu 3 năm 2023-2025",
        "Doanh thu năm 2025|Câu trích|Tổng doanh thu 2023, 2024, 2025",
        "Doanh thu tối thiểu|Doanh thu năm 2025|Doanh thu 2024",
        "Doanh thu|Câu trích|Lợi nhuận trên doanh thu",
        "Doanh thu|Câu trích|Doanh thu dự kiến 2026",
        "Doanh thu|Câu trích|Doanh thu 3 năm",
        "Doanh thu năm 2025|Câu trích|Doanh thu 2023-2025",
        "Doanh thu năm 2025|Câu trích|Doanh thu 2023 – 2025",
        "Doanh thu năm 2025|Câu trích|Doanh thu 2024 và 2025",
        "Doanh thu năm 2025|Câu trích|Doanh thu bình quân 2023-2025",
        "Doanh thu năm 2025|Câu trích|Doanh thu",
        "Doanh thu|Câu trích|Doanh thu 2019",
        "Doanh thu|Câu trích|Doanh thu 2027",
        "Doanh thu bình quân|Câu trích|Tổng doanh thu bình quân 3 năm",
        "Doanh thu bình quân|Trong 5 năm gần nhất|Doanh thu bình quân 3 năm",
        "Doanh thu bình quân|Trong 3 năm gần nhất|Doanh thu bình quân",
        "Doanh thu bình quân 2023-2025|Câu trích|Doanh thu bình quân 2022-2024",
        "Doanh thu|Doanh thu từ hoạt động xây dựng|Doanh thu 2025",
        "Doanh thu|Doanh thu của từng năm|Doanh thu 2025",
        "Doanh thu|Doanh thu của ba năm gần nhất|Doanh thu 2025",
        "Tổng doanh thu|Câu trích|Doanh thu 2025"})
    void khongChacCungMotConSoThiChuaRo(String name, String quote, String itemName) {
        var score = score(name, quote, itemName, 1_000_000_000L);

        assertThat(score.results().getFirst().status()).isEqualTo("chua_ro");
        assertThat(score.conclusion()).isEqualTo("chua_nop_duoc");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "Doanh thu tối thiểu|Doanh thu năm 2025|Doanh thu năm 2025",
        "Doanh thu|Câu trích|Doanh thu công ty",
        "Doanh thu bình quân hằng năm|Của 3 năm gần nhất|Doanh thu bình quân 3 năm 2023-2025",
        "Doanh thu bình quân|Trong 03 năm gần đây|Doanh thu trung bình (2023-2025)",
        "Doanh thu bình quân 2023-2025|Câu trích|Doanh thu bình quân 2023, 2024, 2025"})
    void cungMotConSoThiSoVoiNguong(String name, String quote, String itemName) {
        assertThat(score(name, quote, itemName, 900_000_000L).conclusion()).isEqualTo("san_sang_duyet");
        assertThat(score(name, quote, itemName, 899_999_999L).results().getFirst().status()).isEqualTo("khong_dat");
    }

    private ScoreResponse score(String name, String quote, String itemName, long amount) {
        var requirement = new RequirementResponse(
                UUID.randomUUID(), name, ">= 900.000.000 VND", 7, quote, "Gây loại", null, true, false, null, null, null);
        var item = new CapabilityResponse(
                UUID.randomUUID(), "FINANCE", itemName, "", BigDecimal.valueOf(amount), null);
        return logic.score(
                UUID.randomUUID(), List.of(requirement.id()), List.of(requirement), List.of(item), TODAY);
    }
}
