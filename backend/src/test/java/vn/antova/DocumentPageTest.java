package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

/** M2-12: đọc từng trang HSMT mà công ty đã nạp. */
class DocumentPageTest extends ApiTestSupport {

    @Test
    void docTungTrangGiuDungSoTrangVaXuongDong() throws Exception {
        var token = register(newEmail());
        load(token, "Trang một\\nDòng hai", " ", "Trang ba");
        mvc.perform(get(TENDER + "/document").header("Authorization", token))
                .andExpect(jsonPath("$.data.pageCount").value(2));

        page(token, 1)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.text").value("Trang một\nDòng hai"))
                .andExpect(jsonPath("$.data.pageCount").value(2));
        // Số trang 3 lớn hơn pageCount (2) vì trang trắng ở giữa không được đếm.
        page(token, 3)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.page").value(3))
                .andExpect(jsonPath("$.data.text").value("Trang ba"))
                .andExpect(jsonPath("$.data.pageCount").value(2));
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 2, 4, Integer.MAX_VALUE})
    void trangTrangHoacNgoaiKhoangThiKhongTimThay(int number) throws Exception {
        var token = register(newEmail());
        load(token, "Trang một", " \\n ", "Trang ba");
        page(token, 1).andExpect(status().isOk());

        notFound(page(token, number));
    }

    @Test
    void trangTrangODauVaCuoi() throws Exception {
        var token = register(newEmail());
        load(token, "", "Trang hai", "");

        page(token, 2)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.text").value("Trang hai"))
                .andExpect(jsonPath("$.data.pageCount").value(1));
        notFound(page(token, 1));
        notFound(page(token, 3));
    }

    @Test
    void chuaNapHsmtThiKhongTimThay() throws Exception {
        var token = register(newEmail());

        notFound(page(token, 1));
        notFound(mvc.perform(get("/api/v1/tenders/" + UUID.randomUUID() + "/document/pages/1")
                .header("Authorization", token)));

        load(token, "Trang một");
        page(token, 1).andExpect(status().isOk());
    }

    @Test
    void napLaiThiDocBanMoi() throws Exception {
        var token = register(newEmail());
        load(token, "Bản cũ 1", "Bản cũ 2");
        load(token, "Bản mới");

        page(token, 1)
                .andExpect(jsonPath("$.data.text").value("Bản mới"))
                .andExpect(jsonPath("$.data.pageCount").value(1));
        notFound(page(token, 2));
    }

    @Test
    void moiCongTyChiDocDuocHsmtCuaMinh() throws Exception {
        var owner = register(newEmail());
        var stranger = register(newEmail());
        load(owner, "Bí mật của A", "Trang hai của A");

        notFound(page(stranger, 1));
        notFound(page(stranger, 2));

        load(stranger, "Tài liệu của B");
        page(stranger, 1)
                .andExpect(jsonPath("$.data.text").value("Tài liệu của B"))
                .andExpect(jsonPath("$.data.pageCount").value(1));
        notFound(page(stranger, 2));
        page(owner, 1)
                .andExpect(jsonPath("$.data.text").value("Bí mật của A"))
                .andExpect(jsonPath("$.data.pageCount").value(2));
    }

    @Test
    void khongCoHoacSaiTokenThiBiChan() throws Exception {
        var token = register(newEmail());
        load(token, "Trang một");
        page(token, 1).andExpect(status().isOk());

        mvc.perform(get(TENDER + "/document/pages/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("unauthorized"));
        page("Bearer abc.def.ghi", 1).andExpect(status().isUnauthorized());
    }

    /** Các trang viết theo cú pháp chuỗi JSON, được nối bằng ký tự ngắt trang. */
    private void load(String token, String... pages) throws Exception {
        var body = "{\"content\":\"" + String.join("\\f", pages) + "\"}";
        mvc.perform(json(put(TENDER + "/document"), body).header("Authorization", token))
                .andExpect(status().isOk());
    }

    private ResultActions page(String token, int number) throws Exception {
        return mvc.perform(get(TENDER + "/document/pages/" + number).header("Authorization", token));
    }

    private static void notFound(ResultActions result) throws Exception {
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.error.code").value("not_found"));
    }
}
