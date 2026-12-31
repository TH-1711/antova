package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** Đăng ký có và không có mã mời, và ai được xem mã. */
class InviteRegistrationTest extends RoleTestSupport {

    @Test
    void khongNhapMaThiTaoCongTyVaThanhAdmin() throws Exception {
        var admin = register(newEmail());

        fetch(ME, admin)
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.companyName").value("Minh An Tech"));

        assertThat(inviteCodeOf(admin)).matches("[0-9A-F]{20}");
        assertThat(inviteCodeOf(register(newEmail()))).isNotEqualTo(inviteCodeOf(admin));
    }

    @Test
    void nhapMaThiVaoCongTyDoLamStaff() throws Exception {
        var admin = register(newEmail());
        String companyId = read(fetch(ME, admin), "$.data.companyId");

        // Mã gõ chữ thường, có gạch nối và dấu cách vẫn nhận.
        var typed = " " + inviteCodeOf(admin).toLowerCase().replaceAll("(.{5})", "$1-") + " ";
        var joined = join(typed, "Tên bị bỏ qua")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.user.role").value("STAFF"))
                .andExpect(jsonPath("$.data.user.companyId").value(companyId))
                .andExpect(jsonPath("$.data.user.companyName").value("Minh An Tech"))
                .andExpect(jsonPath("$.data.user.inviteCode").doesNotExist());

        fetch(ME, "Bearer " + read(joined, "$.data.token"))
                .andExpect(jsonPath("$.data.role").value("STAFF"))
                .andExpect(jsonPath("$.data.inviteCode").isEmpty());
    }

    @Test
    void maSaiKieuGiCungBaoMotLoi() throws Exception {
        for (var code : new String[] {"00000000000000000000", "abc", "---", "' or 1=1 --"}) {
            join(code, "Công ty X")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error.code").value("invalid_invite_code"));
        }
    }

    @Test
    void khongCoMaVaKhongCoTenCongTyThiBaoLoi() throws Exception {
        join("", " ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("validation_error"))
                .andExpect(jsonPath("$.error.details[0].field").value("companyName"));
    }

    @Test
    void khongTuChonDuocVaiTroHayCongTy() throws Exception {
        var admin = register(newEmail());
        var body = """
                {"fullName":"Lan","email":"%s","password":"matkhau123","inviteCode":"%s",
                 "role":"ADMIN","companyId":"%s"}
                """.formatted(newEmail(), inviteCodeOf(admin), UUID.randomUUID());

        mvc.perform(json("/api/v1/auth/register", body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.user.role").value("STAFF"))
                .andExpect(jsonPath("$.data.user.companyId").value(read(fetch(ME, admin), "$.data.companyId").toString()));
    }

    private ResultActions join(String inviteCode, String companyName) throws Exception {
        return mvc.perform(json("/api/v1/auth/register", invitation(newEmail(), inviteCode, companyName)));
    }
}
