package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** NO GO lưu theo công ty, và nhật ký giữ đủ mọi lần đổi ý. */
class TenderDecisionTest extends TasteTestSupport {

    private static final String NO_GO = TENDER + "/no-go";
    private static final String DECISIONS = TENDER + "/decisions";
    private static final String DECLINED = "/api/v1/no-go-tenders";

    @Test
    void noGoKemLyDoThiDongNghiepThayConCongTyKhacThiKhong() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);
        var stranger = register(newEmail());

        decline(staff, "  Xa quá, đội đang ở miền Trung  ").andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.choice").value("NO_GO"))
                .andExpect(jsonPath("$.data.reason").value("Xa quá, đội đang ở miền Trung"));

        fetch(DECLINED, admin).andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].tenderId").value(TENDER_ID.toString()))
                .andExpect(jsonPath("$.data[0].reason").value("Xa quá, đội đang ở miền Trung"));
        assertThat(choices(admin)).containsExactly("NO_GO");
        fetch(DECLINED, stranger).andExpect(jsonPath("$.meta.total").value(0));
        assertThat(choices(stranger)).isEmpty();
    }

    @Test
    void khongGhiLyDoVanDuocVaLyDoToanKhoangTrangCoiNhuTrong() throws Exception {
        var token = register(newEmail());
        decline(token, "   ").andExpect(status().isCreated()).andExpect(jsonPath("$.data.reason").isEmpty());
        mvc.perform(json(NO_GO, "{}").header("Authorization", token)).andExpect(status().isCreated());
        fetch(DECLINED, token).andExpect(jsonPath("$.meta.total").value(1));
    }

    @Test
    void boNoGoThiRaKhoiDanhSachNhungNhatKyVanConDu() throws Exception {
        var token = register(newEmail());
        decline(token, "Giá thấp").andExpect(status().isCreated());
        undo(token);
        undo(token);

        fetch(DECLINED, token).andExpect(jsonPath("$.meta.total").value(0));
        assertThat(choices(token)).containsExactly("UNDO", "NO_GO");

        decline(token, "Xa quá").andExpect(status().isCreated());
        fetch(DECLINED, token).andExpect(jsonPath("$.meta.total").value(1))
                .andExpect(jsonPath("$.data[0].reason").value("Xa quá"));
        assertThat(choices(token)).containsExactly("NO_GO", "UNDO", "NO_GO");
    }

    /** Hồ sơ của gói không được mất theo NO GO: gói chỉ bị ẩn, bỏ NO GO là thấy lại. */
    @Test
    void noGoAnGoiKhoiDanhSachChoNhungGiuHoSo() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        move(token, bid, "PREPARING");
        mvc.perform(multipart(bid + "/files").file(new MockMultipartFile(
                        "file", "a.txt", "text/plain", "Nội dung".getBytes(StandardCharsets.UTF_8)))
                .header("Authorization", token)).andExpect(status().isCreated());
        move(token, bid, "SAVED");

        decline(token, "").andExpect(status().isCreated());
        fetch("/api/v1/bids", token).andExpect(jsonPath("$.meta.total").value(0));
        undo(token);

        fetch("/api/v1/bids", token).andExpect(jsonPath("$.data[0].status").value("SAVED"));
        fetch(bid + "/files", token).andExpect(jsonPath("$.data[0].fileName").value("a.txt"));
    }

    @Test
    void bamLaiKhongGhiThemVaKhongXoaLyDoCuaDongNghiep() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);
        decline(admin, "Xa quá").andExpect(status().isCreated());

        decline(staff, "").andExpect(jsonPath("$.data.reason").value("Xa quá"));
        decline(staff, " Xa quá ").andExpect(jsonPath("$.data.reason").value("Xa quá"));
        assertThat(choices(admin)).containsExactly("NO_GO");

        decline(staff, "Giá thấp").andExpect(jsonPath("$.data.reason").value("Giá thấp"));
        assertThat(choices(admin)).containsExactly("NO_GO", "NO_GO");
    }

    @Test
    void goiDangDuThauThiKhongChoNoGoVaKhongMatHoSo() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        move(token, bid, "PREPARING");

        decline(token, "").andExpect(status().isConflict()).andExpect(jsonPath("$.error.code").value("bid_joined"));
        undo(token);

        fetch(bid, token).andExpect(jsonPath("$.data.status").value("PREPARING"));
        assertThat(choices(token)).containsExactly("GO");
    }

    @Test
    void thamGiaLuiLaiVaXoaGoiDeuVaoNhatKy() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        assertThat(choices(token)).isEmpty();

        move(token, bid, "PREPARING");
        move(token, bid, "SUBMITTED");
        move(token, bid, "PREPARING");
        assertThat(choices(token)).containsExactly("GO");

        move(token, bid, "SAVED");
        move(token, bid, "PREPARING");
        mvc.perform(delete(bid).header("Authorization", token)).andExpect(status().isNoContent());
        assertThat(choices(token)).containsExactly("UNDO", "GO", "UNDO", "GO");
    }

    @Test
    void duLieuSaiThiBaoLoiVaKhongGhiGi() throws Exception {
        var token = register(newEmail());
        var missing = "/api/v1/tenders/" + UUID.randomUUID();
        decline(token, "a".repeat(1001)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"));
        mvc.perform(json(missing + "/no-go", "{}").header("Authorization", token)).andExpect(status().isNotFound());
        mvc.perform(delete(missing + "/no-go").header("Authorization", token)).andExpect(status().isNotFound());
        fetch(missing + "/decisions", token).andExpect(status().isNotFound());
        fetch(DECLINED + "?perPage=101", token).andExpect(status().isBadRequest());
        decline(token, "a".repeat(1000)).andExpect(status().isCreated());
        assertThat(choices(token)).containsExactly("NO_GO");
    }

    @Test
    void khongTokenThiBiChanVaCompanyIdTrongBodyBiBoQua() throws Exception {
        unauthorized(json(NO_GO, "{}"));
        unauthorized(delete(NO_GO));
        unauthorized(get(DECISIONS));
        unauthorized(get(DECLINED));

        var victim = register(newEmail());
        var attacker = register(newEmail());
        var body = "{\"companyId\":\"%s\",\"reason\":\"x\"}".formatted(companyOf(victim));
        mvc.perform(json(NO_GO, body).header("Authorization", attacker)).andExpect(status().isCreated());
        assertThat(choices(victim)).isEmpty();
        assertThat(choices(attacker)).containsExactly("NO_GO");
    }

    private ResultActions decline(String token, String reason) throws Exception {
        return mvc.perform(json(NO_GO, "{\"reason\":" + jsonText(reason) + "}").header("Authorization", token));
    }

    private void unauthorized(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request).andExpect(status().isUnauthorized());
    }

    private void undo(String token) throws Exception {
        mvc.perform(delete(NO_GO).header("Authorization", token)).andExpect(status().isNoContent());
    }

    private String saveBid(String token) throws Exception {
        var created = mvc.perform(post(TENDER + "/bids").header("Authorization", token)).andExpect(status().isCreated());
        return "/api/v1/bids/" + read(created, "$.data.id");
    }

    private void move(String token, String bid, String status) throws Exception {
        mvc.perform(json(patch(bid), "{\"status\":\"%s\"}".formatted(status)).header("Authorization", token))
                .andExpect(status().isOk());
    }

    private List<String> choices(String token) throws Exception {
        return read(fetch(DECISIONS, token).andExpect(status().isOk()), "$.data[*].choice");
    }
}
