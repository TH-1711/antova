package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.ContentDisposition;

/** Danh sách, tải về, xóa file và giới hạn số file. */
class CapabilityFileAccessTest extends CapabilityTestSupport {

    @Test
    void danhSachXepMoiNhatTruocVaKhongKemNoiDung() throws Exception {
        var token = register(newEmail());
        uploadedId(token, "cu.pdf", pdf());
        Thread.sleep(20);
        uploadedId(token, "moi.png", bytes(PNG_HEAD, 30));

        fetch(FILES, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].fileName").value(contains("moi.png", "cu.pdf")))
                .andExpect(jsonPath("$.data[0].contentType").value("image/png"))
                .andExpect(jsonPath("$.data[0].sizeBytes").value(30))
                .andExpect(jsonPath("$.data[0].uploadedAt").isNotEmpty())
                .andExpect(jsonPath("$.data[0].content").doesNotExist());
    }

    @Test
    void taiVeDungByteVaHeaderAnToan() throws Exception {
        var token = register(newEmail());
        var content = bytes(PDF_HEAD, 4096);
        var id = uploadedId(token, "Hợp đồng số 1.pdf", content);

        var response = fetch(FILES + "/" + id + "/content", token)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/pdf"))
                .andExpect(content().bytes(content))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn().getResponse();

        var disposition = ContentDisposition.parse(response.getHeader("Content-Disposition"));
        assertThat(disposition.isAttachment()).isTrue();
        assertThat(disposition.getFilename()).isEqualTo("Hợp đồng số 1.pdf");
    }

    @Test
    void xoaFileChuaDungThi204RoiKhongConNua() throws Exception {
        var token = register(newEmail());
        var id = uploadedId(token, "a.pdf", pdf());

        remove(FILES + "/" + id, token).andExpect(status().isNoContent());

        fetch(FILES + "/" + id + "/content", token).andExpect(status().isNotFound());
        remove(FILES + "/" + id, token).andExpect(status().isNotFound());
        fetch(FILES, token).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void fileKhongTonTaiThi404() throws Exception {
        var token = register(newEmail());
        var missing = FILES + "/" + UUID.randomUUID();

        fetch(missing + "/content", token).andExpect(status().isNotFound());
        remove(missing, token).andExpect(status().isNotFound());
    }

    @Test
    void fileDangLamMinhChungThiKhongXoaDuocChoDenKhiGoRa() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "a.pdf", pdf());
        var fact = factId(token, factWith("evidence", array(evidence(file, 1))));

        remove(FILES + "/" + file, token)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("file_in_use"));
        fetch(FILES + "/" + file + "/content", token).andExpect(status().isOk());

        putFact(fact, toJson(validFact()), token).andExpect(status().isOk());
        remove(FILES + "/" + file, token).andExpect(status().isNoContent());
    }

    @Test
    void xoaMucNangLucCuThiXoaLuonMinhChungNhungGiuFile() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "a.pdf", pdf());
        var fact = factId(token, factWith("evidence", array(evidence(file, 1), evidence(file, 2))));

        remove(CAPABILITIES + "/" + fact, token).andExpect(status().isNoContent());

        fetch(FACTS, token).andExpect(jsonPath("$.data.length()").value(0));
        fetch(FILES, token).andExpect(jsonPath("$.data.length()").value(1));
        remove(FILES + "/" + file, token).andExpect(status().isNoContent());
    }

    @Test
    void fileThu101BiTuChoiVaGioiHanTinhRiengTungCongTy() throws Exception {
        var token = register(newEmail());
        var first = uploadedId(token, "1.pdf", pdf());
        for (int i = 2; i <= 100; i++) {
            uploadedId(token, i + ".pdf", pdf());
        }

        upload(token, "101.pdf", pdf())
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("file_limit"));
        uploadedId(register(newEmail()), "khac.pdf", pdf());

        remove(FILES + "/" + first, token).andExpect(status().isNoContent());
        uploadedId(token, "101.pdf", pdf());
    }
}
