package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import vn.antova.common.ai.AiClient;
import vn.antova.forecast.repo.BidFileRepo;
import vn.antova.forecast.service.BidFileService;

/** Bảng giá: không có quyền thì không xem, không tải, không thay, không xóa. AI không đọc file của gói. */
class PriceAccessTest extends DossierTestSupport {

    @Test
    void khongCoQuyenThiKhongDungDuocBangGia() throws Exception {
        var admin = register(newEmail());
        var staff = staffOf(admin);
        var bid = saveBid(admin);
        var item = priceItem(bid, admin);
        var url = bid + "/dossier-items/" + item;
        attach(url, "gia.txt", staff).andExpect(status().isForbidden());
        attach(url, "gia.txt", admin).andExpect(status().isCreated());
        var file = bid + "/files/" + JsonPath.read(
                read(bid + "/files", admin).andReturn().getResponse().getContentAsString(), "$.data[0].id");

        read(bid + "/files", staff)
                .andExpect(jsonPath("$.data[0].fileName").value("Đã có bảng giá, bạn không có quyền xem"));
        read(file + "/content", staff).andExpect(status().isForbidden());
        upload(bid, "gia.txt", text("đè"), staff).andExpect(status().isForbidden());
        mvc.perform(delete(file).header("Authorization", staff)).andExpect(status().isForbidden());

        var staffId = read(fetch(ME, staff), "$.data.id");
        choose(bid, "\"" + staffId + "\"", staff).andExpect(status().isForbidden());
        choose(bid, "\"" + staffId + "\"", admin).andExpect(status().isOk());
        read(file + "/content", staff).andExpect(status().isOk());
        choose(bid, "", admin).andExpect(status().isOk());
        read(file + "/content", staff).andExpect(status().isForbidden());

        var stranger = read(fetch(ME, register(newEmail())), "$.data.id");
        choose(bid, "\"" + stranger + "\"", admin).andExpect(status().isBadRequest());
    }

    @Test
    void lopGoiAiKhongDuocDocFileCuaGoi() {
        var classes = new ClassFileImporter()
                .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                .importPackages("vn.antova");
        var files = Set.of(BidFileService.class.getName(), BidFileRepo.class.getName());
        var leaking = classes.stream()
                .filter(c -> uses(c, Set.of(AiClient.class.getName())) && uses(c, files))
                .map(JavaClass::getSimpleName)
                .toList();
        assertThat(leaking).isEmpty();
    }

    private static boolean uses(JavaClass type, Set<String> targets) {
        return type.getDirectDependenciesFromSelf().stream()
                .anyMatch(d -> targets.contains(d.getTargetClass().getName()));
    }

    private String priceItem(String bid, String token) throws Exception {
        var body = mvc.perform(json(bid + "/dossier-items", "{\"name\":\"Bảng giá\",\"kind\":\"PRICE\",\"required\":false}")
                        .header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.data[0].id");
    }

    private org.springframework.test.web.servlet.ResultActions attach(String item, String name, String token)
            throws Exception {
        var file = new MockMultipartFile("file", name, "application/octet-stream", text("giá"));
        return mvc.perform(multipart(item + "/files").file(file).header("Authorization", token));
    }

    private org.springframework.test.web.servlet.ResultActions choose(String bid, String ids, String token)
            throws Exception {
        var body = "{\"userIds\":[" + ids + "]}";
        return mvc.perform(json(put(bid + "/price-viewers"), body).header("Authorization", token));
    }
}
