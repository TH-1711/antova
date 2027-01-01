package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Xác nhận chỉ số, mất xác nhận khi sửa, và các endpoint cũ không đổi dạng JSON. */
class CapabilityConfirmationTest extends CapabilityTestSupport {

    @Test
    void xacNhanChiSoCoMinhChung() throws Exception {
        var token = register(newEmail());
        var id = factWithEvidence(token);

        confirm(id, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.confirmed").value(true))
                .andExpect(jsonPath("$.data.confirmedAt").isNotEmpty())
                .andExpect(jsonPath("$.data.evidence.length()").value(1));
        fetch(FACTS, token).andExpect(jsonPath("$.data[0].confirmed").value(true));
    }

    @Test
    void xacNhanLaiGiuThoiDiemCu() throws Exception {
        var token = register(newEmail());
        var id = factWithEvidence(token);
        confirm(id, token).andExpect(status().isOk());
        String first = read(fetch(FACTS, token), "$.data[0].confirmedAt");
        Thread.sleep(20);

        confirm(id, token).andExpect(status().isOk()).andExpect(jsonPath("$.data.confirmed").value(true));

        String second = read(fetch(FACTS, token), "$.data[0].confirmedAt");
        assertThat(second).isNotNull().isEqualTo(first);
    }

    @Test
    void chuaCoMinhChungThiBaoEvidenceRequired() throws Exception {
        var token = register(newEmail());
        var id = factId(token, toJson(validFact()));

        confirm(id, token)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("evidence_required"));
        fetch(FACTS, token).andExpect(jsonPath("$.data[0].confirmed").value(false));
    }

    @Test
    void mucKhongCoFieldHoacKhongTonTaiThi404() throws Exception {
        var token = register(newEmail());

        confirm(oldItemId(token, "CONTRACT", "Mục cũ"), token).andExpect(status().isNotFound());
        confirm(UUID.randomUUID().toString(), token).andExpect(status().isNotFound());
    }

    @Test
    void suaChiSoThiMatXacNhan() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "a.pdf", pdf());
        var body = factWith("evidence", array(evidence(file, 1)));
        var id = factId(token, body);
        confirm(id, token).andExpect(status().isOk());

        putFact(id, body, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.confirmed").value(false))
                .andExpect(jsonPath("$.data.confirmedAt").value(nullValue()));
        fetch(FACTS, token).andExpect(jsonPath("$.data[0].confirmed").value(false));
    }

    @Test
    void suaBangPutCuThiMatXacNhanNhungGiuFieldVaMinhChung() throws Exception {
        var token = register(newEmail());
        var id = factWithEvidence(token);
        confirm(id, token).andExpect(status().isOk());
        var request = json(put(CAPABILITIES + "/" + id), "{\"name\":\"Tên mới\",\"amount\":7}");

        mvc.perform(request.header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Tên mới"))
                .andExpect(jsonPath("$.data.field").doesNotExist());

        fetch(FACTS, token)
                .andExpect(jsonPath("$.data[0].name").value("Tên mới"))
                .andExpect(jsonPath("$.data[0].value").value(7))
                .andExpect(jsonPath("$.data[0].field").value(FIELD))
                .andExpect(jsonPath("$.data[0].evidence.length()").value(1))
                .andExpect(jsonPath("$.data[0].confirmed").value(false))
                .andExpect(jsonPath("$.data[0].confirmedAt").value(nullValue()));
    }

    @Test
    void danhSachCuGiuNguyenDangJsonVaLayValueLamAmount() throws Exception {
        var token = register(newEmail());
        confirm(factWithEvidence(token), token).andExpect(status().isOk());

        fetch(CAPABILITIES + "?kind=CONTRACT", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].amount").value(1200000000))
                .andExpect(jsonPath("$.data[0].field").doesNotExist())
                .andExpect(jsonPath("$.data[0].value").doesNotExist())
                .andExpect(jsonPath("$.data[0].unit").doesNotExist())
                .andExpect(jsonPath("$.data[0].evidence").doesNotExist())
                .andExpect(jsonPath("$.data[0].confirmed").doesNotExist());
    }

    private String factWithEvidence(String token) throws Exception {
        var file = uploadedId(token, "a.pdf", pdf());
        return factId(token, factWith("evidence", array(evidence(file, 1))));
    }
}
