package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** Ràng buộc của hai bảng báo sớm, và việc cần chuẩn bị ở trang sau. */
class EarlyAlertSchemaTest extends EarlyAlertTestSupport {

    @Test
    void trungMaKeHoachThiDatabaseChan() {
        insert(plan("KH-01"));

        assertThatThrownBy(() -> insert(plan("KH-01"))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void trungThuTuViecTrongMotLinhVucThiDatabaseChan() {
        prepare(SOFTWARE, 1, "Việc một", true);
        prepare(EQUIPMENT, 1, "Việc khác lĩnh vực", true);

        assertThatThrownBy(() -> prepare(SOFTWARE, 1, "Việc trùng", true))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void keHoachTroToiGoiThauKhongTonTaiThiDatabaseChan() {
        assertThatThrownBy(() -> insert(plan("KH-01").tender(UUID.randomUUID())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void trangSauVanCoViecCanChuanBiCuaLinhVucChiCoOTrangDo() throws Exception {
        var token = register(newEmail());
        prepare(SOFTWARE, 1, "Việc phần mềm", true);
        prepare(EQUIPMENT, 1, "Việc thiết bị", false);
        insert(plan("KH-01"), plan("KH-02").category(EQUIPMENT));

        var response = list(ALERTS, token, "page", "2", "perPage", "1");

        List<Object> preparations = read(response, "$.data[0].preparations");
        assertThat(preparations).containsExactly(Map.of("task", "Việc thiết bị", "sample", false));
    }
}
