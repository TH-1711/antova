package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

/** File hồ sơ dưới /api/v1/bids/{id}/files: hai vai trò dùng được, công ty khác không thấy. */
class DossierFileTest extends DossierTestSupport {

    @Test
    void nhanVienTaiLenXemTaiVeVaXoaDuoc() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);
        var bid = saveBid(staff);

        upload(bid, "don.txt", text("Đơn dự thầu"), staff).andExpect(status().isCreated());
        var body = upload(bid, "don.txt", text("Bản sửa"), admin)
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        var url = bid + "/files/" + JsonPath.read(body, "$.data.id");

        read(bid + "/files", staff)
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].contentType").value("text/plain"));
        read(url + "/content", staff)
                .andExpect(content().bytes(text("Bản sửa")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"));
        mvc.perform(delete(url).header("Authorization", staff)).andExpect(status().isNoContent());
        read(bid + "/files", staff).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void saiLoaiRongHoacQuaCoThiTuChoi() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);

        upload(bid, "a.exe", text("MZ"), token).andExpect(jsonPath("$.error.code").value("file_type_not_allowed"));
        upload(bid, "a.pdf", text("không phải pdf"), token).andExpect(status().isBadRequest());
        upload(bid, "a.txt", new byte[] {'a', 0, 'b'}, token).andExpect(status().isBadRequest());
        upload(bid, "a.txt", new byte[0], token).andExpect(jsonPath("$.error.code").value("file_empty"));
        upload(bid, "a.pdf", new byte[10 * 1024 * 1024 + 1], token)
                .andExpect(jsonPath("$.error.code").value("file_too_large"));
        upload(bid, "a.pdf", text("%PDF-1.7"), token).andExpect(status().isCreated());
    }

    @Test
    void daNopThiKhoaFile() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        var body = upload(bid, "a.txt", text("A"), token).andReturn().getResponse().getContentAsString();
        var url = bid + "/files/" + JsonPath.read(body, "$.data.id");
        move(bid, "PREPARING", token);
        move(bid, "SUBMITTED", token).andExpect(jsonPath("$.data.dossierLocked").value(true));

        upload(bid, "b.txt", text("B"), token).andExpect(jsonPath("$.error.code").value("dossier_locked"));
        mvc.perform(delete(url).header("Authorization", token)).andExpect(status().isConflict());
    }

    @Test
    void daNopThiKhongXoaDuocGoi() throws Exception {
        var token = register(newEmail());
        var bid = saveBid(token);
        move(bid, "PREPARING", token);
        move(bid, "SUBMITTED", token);

        mvc.perform(delete(bid).header("Authorization", token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("dossier_locked"));
        move(bid, "WON", token);
        mvc.perform(delete(bid).header("Authorization", token)).andExpect(status().isConflict());

        move(bid, "SUBMITTED", token);
        move(bid, "PREPARING", token);
        mvc.perform(delete(bid).header("Authorization", token)).andExpect(status().isNoContent());
    }

    @Test
    void congTyKhacKhongThayFile() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        var bid = saveBid(owner);
        var body = upload(bid, "a.txt", text("A"), owner).andReturn().getResponse().getContentAsString();
        var id = (String) JsonPath.read(body, "$.data.id");
        var theirs = saveBid(stranger);

        read(bid + "/files", stranger).andExpect(status().isNotFound());
        upload(bid, "b.txt", text("B"), stranger).andExpect(status().isNotFound());
        read(bid + "/files/" + id + "/content", stranger).andExpect(status().isNotFound());
        read(theirs + "/files/" + id + "/content", stranger).andExpect(status().isNotFound());
        mvc.perform(delete(theirs + "/files/" + id).header("Authorization", stranger))
                .andExpect(status().isNotFound());
        read(bid + "/files", owner).andExpect(jsonPath("$.data.length()").value(1));
    }
}
