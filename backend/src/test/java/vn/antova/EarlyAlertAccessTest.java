package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Phân quyền báo sớm: cần token, lọc theo khẩu vị công ty trong token, ADMIN và STAFF như nhau. */
class EarlyAlertAccessTest extends EarlyAlertTestSupport {

    private static final String SOFTWARE_ONLY = profile(List.of(SOFTWARE), List.of(), null, null);
    private static final String EQUIPMENT_ONLY = profile(List.of(EQUIPMENT), List.of(), null, null);

    @Test
    void khongTokenHoacTokenSaiThiBiChan() throws Exception {
        unauthorized(get(ALERTS));
        unauthorized(get(ALERTS).header("Authorization", "Bearer abc.def.ghi"));
    }

    @Test
    void khauViCuaCongTyNayKhongAnhHuongCongTyKhac() throws Exception {
        var mine = register(newEmail());
        var other = register(newEmail());
        insert(plan("KH-01"), plan("KH-02").category(EQUIPMENT));

        saved(mine, SOFTWARE_ONLY);
        assertThat(planCodes(mine)).containsExactly("KH-01");
        assertThat(planCodes(other)).containsExactly("KH-01", "KH-02");

        saved(other, EQUIPMENT_ONLY);
        assertThat(planCodes(mine)).containsExactly("KH-01");
        assertThat(planCodes(other)).containsExactly("KH-02");
    }

    @Test
    void companyIdClientGuiQuaQueryBiBoQua() throws Exception {
        var victim = register(newEmail());
        var attacker = register(newEmail());
        saved(victim, SOFTWARE_ONLY);
        saved(attacker, EQUIPMENT_ONLY);
        insert(plan("KH-01"), plan("KH-02").category(EQUIPMENT));
        var victimId = companyOf(victim).toString();

        assertThat(planCodes(attacker, "companyId", victimId)).containsExactly("KH-02");
        assertThat(planCodes(victim, "companyId", companyOf(attacker).toString())).containsExactly("KH-01");
    }

    @Test
    void staffThayGiongAdmin() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);
        prepare(SOFTWARE, 1, "Rà hợp đồng tương tự", true);
        insert(plan("KH-01"), plan("KH-02").category(EQUIPMENT));
        saved(admin, SOFTWARE_ONLY);

        assertThat(planCodes(staff)).containsExactly("KH-01");
        assertThat(alerts(staff)).isEqualTo(alerts(admin));
    }

    private void unauthorized(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
    }
}
