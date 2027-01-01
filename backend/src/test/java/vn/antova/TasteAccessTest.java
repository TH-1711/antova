package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Phân quyền: cần token, khẩu vị riêng theo công ty, ADMIN và STAFF dùng chung. */
class TasteAccessTest extends TasteTestSupport {

    private static final String SOFTWARE = profile(List.of("Phần mềm"), List.of(), null, null);
    private static final String EQUIPMENT = profile(List.of("Thiết bị"), List.of(), null, null);

    @Test
    void khongTokenHoacTokenSaiThiBiChan() throws Exception {
        unauthorized(get(PROFILE));
        unauthorized(json(put(PROFILE), SOFTWARE));
        unauthorized(json(put(PROFILE), "{}"));
        unauthorized(get(TENDERS));
        unauthorized(get(REJECTED));
        unauthorized(get(TENDER + "/match"));
        unauthorized(get(PROFILE).header("Authorization", "Bearer abc.def.ghi"));
        unauthorized(json(put(PROFILE), SOFTWARE).header("Authorization", "Bearer abc.def.ghi"));
    }

    @Test
    void khauViCuaCongTyNayKhongAnhHuongCongTyKhac() throws Exception {
        var mine = register(newEmail());
        var other = register(newEmail());
        saved(mine, SOFTWARE);

        assertThat(profileOf(other)).containsEntry("categories", List.of());
        assertThat(codes(TENDERS, other)).containsExactlyElementsOf(ALL);
        assertThat(rejected(other)).isEmpty();
        assertThat(match(other, tenderId(NETWORK))).isEmpty();
        assertThat(stored(other)).isEmpty();

        var mineRows = stored(mine);
        saved(other, EQUIPMENT);

        assertThat(profileOf(mine)).containsEntry("categories", List.of("Phần mềm"));
        assertThat(codes(TENDERS, mine)).containsExactly(LICENSE, DOCUMENTS);
        assertThat(codes(TENDERS, other)).containsExactly(NETWORK);
        assertThat(stored(mine)).hasSize(3).containsExactlyInAnyOrderElementsOf(mineRows);
        assertThat(stored(other)).hasSize(4);
    }

    @Test
    void companyIdClientGuiTrongBodyHoacQueryBiBoQua() throws Exception {
        var victim = register(newEmail());
        var attacker = register(newEmail());
        saved(victim, SOFTWARE);
        var victimId = companyOf(victim).toString();
        var victimRows = stored(victim);

        saved(attacker, "{\"companyId\":\"%s\",".formatted(victimId) + EQUIPMENT.substring(1));
        save(attacker, SOFTWARE.replace("Phần mềm", "Xây lắp")).andExpect(status().isOk());
        var query = PROFILE + "?companyId=" + victimId;
        mvc.perform(json(put(query), EQUIPMENT).header("Authorization", attacker)).andExpect(status().isOk());

        assertThat(profileOf(victim)).containsEntry("categories", List.of("Phần mềm"));
        assertThat(stored(victim)).containsExactlyInAnyOrderElementsOf(victimRows);
        fetch(query, attacker).andExpect(jsonPath("$.data.categories[0]").value("Thiết bị"));
        assertThat(codes(TENDERS, attacker, "companyId", victimId)).containsExactly(NETWORK);
        assertThat(codes(REJECTED, attacker, "companyId", victimId))
                .containsExactly(MONITORING, LICENSE, DOCUMENTS, SERVER_ROOM);
    }

    @Test
    void staffThayVaSuaCungKhauViVoiAdmin() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);
        saved(admin, SOFTWARE);

        assertThat(profileOf(staff)).containsEntry("categories", List.of("Phần mềm"));
        assertThat(codes(TENDERS, staff)).containsExactly(LICENSE, DOCUMENTS);
        assertThat(rejected(staff)).isEqualTo(rejected(admin));

        saved(staff, EQUIPMENT);

        assertThat(profileOf(admin)).containsEntry("categories", List.of("Thiết bị"));
        assertThat(codes(TENDERS, admin)).containsExactly(NETWORK);
        assertThat(match(admin, tenderId(LICENSE))).containsExactly(category("Phần mềm"));
        assertThat(stored(admin)).hasSize(4);
    }

    private void unauthorized(MockHttpServletRequestBuilder request) throws Exception {
        mvc.perform(request)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
    }
}
