package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.RequestBuilder;

/** Công ty khác và người chưa đăng nhập không chạm được dữ liệu. */
class CapabilityIsolationTest extends CapabilityTestSupport {

    @Test
    void khongCoTokenThiMoiEndpointDeu401() throws Exception {
        var id = "/" + UUID.randomUUID();
        var file = new MockMultipartFile("file", "a.pdf", "application/pdf", pdf());

        assertUnauthorized(multipart(FILES).file(file));
        assertUnauthorized(get(FILES));
        assertUnauthorized(get(FILES + id + "/content"));
        assertUnauthorized(delete(FILES + id));
        assertUnauthorized(get(FACTS));
        assertUnauthorized(json(FACTS, toJson(validFact())));
        assertUnauthorized(json(put(FACTS + id), toJson(validFact())));
        assertUnauthorized(post(FACTS + id + "/confirmation"));
    }

    @Test
    void congTyKhacKhongXemTaiHayXoaDuocFile() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var file = uploadedId(owner, "mat.pdf", pdf());

        fetch(FILES, stranger).andExpect(jsonPath("$.data.length()").value(0));
        fetch(FILES + "/" + file + "/content", stranger).andExpect(status().isNotFound());
        remove(FILES + "/" + file, stranger).andExpect(status().isNotFound());

        fetch(FILES + "/" + file + "/content", owner).andExpect(status().isOk());
    }

    @Test
    void congTyKhacKhongPhanBietDuocFileCoDangDuocDungHayKhong() throws Exception {
        var owner = register(newEmail());
        var file = uploadedId(owner, "mat.pdf", pdf());
        factId(owner, factWith("evidence", array(evidence(file, 1))));

        remove(FILES + "/" + file, register(newEmail())).andExpect(status().isNotFound());
    }

    @Test
    void congTyKhacKhongXemSuaXacNhanHayXoaDuocChiSo() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var file = uploadedId(owner, "a.pdf", pdf());
        var id = factId(owner, factWith("evidence", array(evidence(file, 1))));

        fetch(FACTS, stranger).andExpect(jsonPath("$.data.length()").value(0));
        putFact(id, toJson(validFact()), stranger).andExpect(status().isNotFound());
        confirm(id, stranger).andExpect(status().isNotFound());
        remove(CAPABILITIES + "/" + id, stranger).andExpect(status().isNotFound());

        fetch(FACTS, owner)
                .andExpect(jsonPath("$.data[0].id").value(id))
                .andExpect(jsonPath("$.data[0].evidence.length()").value(1))
                .andExpect(jsonPath("$.data[0].confirmed").value(false));
    }

    @Test
    void khongGanDuocFileCuaCongTyKhacLamMinhChung() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var foreign = uploadedId(owner, "cua-ho.pdf", pdf());
        var mine = uploadedId(stranger, "cua-toi.pdf", pdf());
        var id = factId(stranger, factWith("evidence", array(evidence(mine, 1))));
        var mixed = factWith("evidence", array(evidence(mine, 1), evidence(foreign, 1)));

        createFact(stranger, mixed).andExpect(status().isNotFound());
        putFact(id, mixed, stranger).andExpect(status().isNotFound());

        fetch(FACTS, stranger)
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].evidence.length()").value(1))
                .andExpect(jsonPath("$.data[0].evidence[0].fileId").value(mine));
        remove(FILES + "/" + foreign, owner).andExpect(status().isNoContent());
    }

    private void assertUnauthorized(RequestBuilder request) throws Exception {
        mvc.perform(request).andExpect(status().isUnauthorized());
    }
}
