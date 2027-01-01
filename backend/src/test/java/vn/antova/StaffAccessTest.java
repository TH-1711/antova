package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

/** STAFF bị chặn ở kho năng lực, và hai công ty không thấy dữ liệu của nhau. */
class StaffAccessTest extends RoleTestSupport {

    private static final String LIST = CAPABILITIES + "?kind=CONTRACT";

    @Test
    void staffKhongGhiDuocKhoNangLuc() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);
        var file = uploadedId(admin, "a.pdf", pdf());
        var fact = factId(admin, factWith("evidence", array(evidence(file, 1))));
        var item = CAPABILITIES + "/" + fact;

        forbidden(mvc.perform(json(LIST, "{\"name\":\"a\"}").header("Authorization", staff)));
        forbidden(mvc.perform(json(put(item), "{\"name\":\"a\"}").header("Authorization", staff)));
        forbidden(remove(item, staff));
        forbidden(createFact(staff, toJson(validFact())));
        forbidden(putFact(fact, toJson(validFact()), staff));
        forbidden(confirm(fact, staff));
        forbidden(upload(staff, "b.pdf", pdf()));
        forbidden(remove(FILES + "/" + file, staff));
        // Dữ liệu sai cũng 403 chứ không lộ kiểm tra đầu vào.
        forbidden(mvc.perform(post(CAPABILITIES).header("Authorization", staff)));
    }

    @Test
    void staffKhongDocDuocKhoNangLuc() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);
        var file = uploadedId(admin, "a.pdf", pdf());

        forbidden(fetch(LIST, staff));
        forbidden(fetch(FACTS, staff));
        forbidden(fetch(FILES, staff));
        forbidden(fetch(FILES + "/" + file + "/content", staff));
        fetch(FILES, admin).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void staffChiThayDuLieuCongTyMinh() throws Exception {
        var mine = register(newEmail());
        var other = register(newEmail());
        var staff = staffOf(mine);
        mvc.perform(post(TENDER + "/bids").header("Authorization", other)).andExpect(status().isCreated());

        fetch("/api/v1/bids", staff).andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(post(TENDER + "/bids").header("Authorization", mine)).andExpect(status().isCreated());
        fetch("/api/v1/bids", staff).andExpect(jsonPath("$.data.length()").value(1));
        fetch(ME, staff).andExpect(jsonPath("$.data.companyId")
                .value(read(fetch(ME, mine), "$.data.companyId").toString()));
    }

    @Test
    void staffCuaCongTyKhacKhongLayDuocFileVaKhongSuaDuocGoiDuThau() throws Exception {
        var mine = register(newEmail());
        var outsider = staffOf(register(newEmail()));
        var file = uploadedId(mine, "mat.pdf", pdf());
        var bid = read(mvc.perform(post(TENDER + "/bids").header("Authorization", mine)), "$.data.id");

        forbidden(fetch(FILES + "/" + file + "/content", outsider));
        fetch("/api/v1/bids/" + bid, outsider).andExpect(status().isNotFound());
        remove("/api/v1/bids/" + bid, outsider).andExpect(status().isNotFound());
        fetch("/api/v1/bids", outsider).andExpect(jsonPath("$.data.length()").value(0));
    }

    private static void forbidden(ResultActions result) throws Exception {
        result.andExpect(status().isForbidden()).andExpect(jsonPath("$.error.code").value("forbidden"));
    }
}
