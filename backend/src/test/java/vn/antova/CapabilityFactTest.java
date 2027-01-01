package vn.antova;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Tạo, thay và liệt kê chỉ số năng lực. */
class CapabilityFactTest extends CapabilityTestSupport {

    @Test
    void taoChiSoKemMinhChungVaGiayToConThieu() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "hop-dong.pdf", pdf());
        var fact = validFact();
        fact.put("detail", quoted("Cung cấp phần mềm"));
        fact.put("unit", quoted("VND"));
        fact.put("expiresOn", quoted("2027-06-30"));
        fact.put("evidence", array(evidence(file, 3)));
        fact.put("missingDocs", array(quoted("bien_ban_nghiem_thu")));

        createFact(token, toJson(fact))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").isNotEmpty())
                .andExpect(jsonPath("$.data.kind").value("CONTRACT"))
                .andExpect(jsonPath("$.data.name").value("Hợp đồng 2025"))
                .andExpect(jsonPath("$.data.detail").value("Cung cấp phần mềm"))
                .andExpect(jsonPath("$.data.field").value(FIELD))
                .andExpect(jsonPath("$.data.value").value(1200000000))
                .andExpect(jsonPath("$.data.unit").value("VND"))
                .andExpect(jsonPath("$.data.expiresOn").value("2027-06-30"))
                .andExpect(jsonPath("$.data.evidence[0].fileId").value(file))
                .andExpect(jsonPath("$.data.evidence[0].file").value("hop-dong.pdf"))
                .andExpect(jsonPath("$.data.evidence[0].page").value(3))
                .andExpect(jsonPath("$.data.missingDocs").value(contains("bien_ban_nghiem_thu")))
                .andExpect(jsonPath("$.data.confirmed").value(false))
                .andExpect(jsonPath("$.data.confirmedAt").value(nullValue()));
    }

    @Test
    void chiCanBonOBatBuocVaValueBang0() throws Exception {
        createFact(register(newEmail()), factWith("value", "0"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.value").value(0))
                .andExpect(jsonPath("$.data.detail").value(""))
                .andExpect(jsonPath("$.data.unit").value(nullValue()))
                .andExpect(jsonPath("$.data.expiresOn").value(nullValue()))
                .andExpect(jsonPath("$.data.evidence.length()").value(0))
                .andExpect(jsonPath("$.data.missingDocs.length()").value(0));
    }

    @Test
    void trangBoTrongLaTrang1VaMinhChungTrungDuocGop() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "a.pdf", pdf());
        var items = array(evidence(file, null), evidence(file, 1), evidence(file, 2), evidence(file, 2));

        createFact(token, factWith("evidence", items))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.evidence[*].page").value(containsInAnyOrder(1, 2)));
        fetch(FACTS, token).andExpect(jsonPath("$.data[0].evidence.length()").value(2));
    }

    @Test
    void danhSachXepTheoKindRoiTenVaDungMinhChungTungMuc() throws Exception {
        var token = register(newEmail());
        var first = uploadedId(token, "1.pdf", pdf());
        var second = uploadedId(token, "2.pdf", pdf());
        var product = validFact();
        product.put("kind", quoted("PRODUCT"));
        product.put("name", quoted("A"));
        factId(token, toJson(product));
        var b = validFact();
        b.put("name", quoted("B"));
        b.put("evidence", array(evidence(second, 5)));
        factId(token, toJson(b));
        var a = validFact();
        a.put("name", quoted("A"));
        a.put("evidence", array(evidence(first, 4)));
        factId(token, toJson(a));
        oldItemId(token, "CONTRACT", "Mục cũ không có chỉ số");

        fetch(FACTS, token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].kind").value(contains("CONTRACT", "CONTRACT", "PRODUCT")))
                .andExpect(jsonPath("$.data[*].name").value(contains("A", "B", "A")))
                .andExpect(jsonPath("$.data[0].evidence[*].file").value(contains("1.pdf")))
                .andExpect(jsonPath("$.data[1].evidence[*].file").value(contains("2.pdf")))
                .andExpect(jsonPath("$.data[2].evidence.length()").value(0));
    }

    @Test
    void putThayToanBoKeCaKhiGuiLaiMinhChungCu() throws Exception {
        var token = register(newEmail());
        var file = uploadedId(token, "a.pdf", pdf());
        var full = validFact();
        full.put("unit", quoted("VND"));
        full.put("evidence", array(evidence(file, 1)));
        full.put("missingDocs", array(quoted("bien_ban")));
        var id = factId(token, toJson(full));

        putFact(id, toJson(full), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.evidence.length()").value(1));
        putFact(id, factWith("value", "5"), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.value").value(5))
                .andExpect(jsonPath("$.data.unit").value(nullValue()))
                .andExpect(jsonPath("$.data.evidence.length()").value(0))
                .andExpect(jsonPath("$.data.missingDocs.length()").value(0));
        fetch(FACTS, token)
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].value").value(5))
                .andExpect(jsonPath("$.data[0].evidence.length()").value(0));
    }

    @Test
    void putKhacKindThiBaoKindMismatchVaMucKhongDoi() throws Exception {
        var token = register(newEmail());
        var id = factId(token, toJson(validFact()));

        putFact(id, factWith("kind", quoted("FINANCE")), token)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("kind_mismatch"));
        fetch(FACTS, token).andExpect(jsonPath("$.data[0].kind").value("CONTRACT"));
    }

    @Test
    void putGanChiSoVaoMucNangLucCu() throws Exception {
        var token = register(newEmail());
        var id = oldItemId(token, "CONTRACT", "Mục cũ");
        fetch(FACTS, token).andExpect(jsonPath("$.data.length()").value(0));

        putFact(id, toJson(validFact()), token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.field").value(FIELD));
        fetch(FACTS, token).andExpect(jsonPath("$.data[*].id").value(contains(id)));
    }

    @Test
    void putMucKhongTonTaiThi404() throws Exception {
        var request = json(put(FACTS + "/" + UUID.randomUUID()), toJson(validFact()));

        mvc.perform(request.header("Authorization", register(newEmail()))).andExpect(status().isNotFound());
    }
}
