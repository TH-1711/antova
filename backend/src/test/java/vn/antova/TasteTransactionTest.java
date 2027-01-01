package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Lưu khẩu vị và thay lý do loại là một việc: hỏng giữa chừng thì không được lệch nhau. */
class TasteTransactionTest extends TasteTestSupport {

    /** Ép lệnh ghi lý do loại của riêng công ty này hỏng bằng một ràng buộc tạm. */
    @Test
    void ghiLyDoLoaiHongThiKhauViVaLyDoCuGiuNguyen() throws Exception {
        var token = register(newEmail());
        saved(token, profile(List.of("Phần mềm"), List.of(), null, null));
        var rows = stored(token);
        jdbc.execute("alter table tender_rejection add constraint tam_chan check (company_id <> '"
                + companyOf(token) + "' or code <> 'PRICE_LOW') nocheck");
        try {
            save(token, priceRange(2_000_000_000L, null)).andExpect(status().isConflict());

            assertThat(profileOf(token))
                    .containsEntry("categories", List.of("Phần mềm"))
                    .containsEntry("minPrice", null);
            assertThat(stored(token)).containsExactlyInAnyOrderElementsOf(rows);
        } finally {
            jdbc.execute("alter table tender_rejection drop constraint tam_chan");
        }
    }
}
