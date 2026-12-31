package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.persistence.AiMode;

/** Hàm dùng chung của các test xác nhận yêu cầu. Không khai thêm bean hay cấu hình. */
abstract class RequirementTestSupport extends ApiTestSupport {

    static final String NAME = "Hợp đồng tương tự";
    static final String CONDITION = ">= 900.000.000 VND";
    static final String QUOTE = "Có quy mô tối thiểu";
    static final String SEVERITY = "Gây loại";
    static final String FIELD = "company.similar_contract_amount";

    /** Trích xong hai yêu cầu (trang 1 và trang 3), trả Location của lần trích. */
    String extract(String token) throws Exception {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement(NAME, CONDITION, 1, QUOTE, SEVERITY, FIELD),
                new ExtractedRequirement("Bảo lãnh dự thầu", ">= 150 ngày", 3, "Hiệu lực 150 ngày", SEVERITY, "loai.la"))));
        var location = mvc.perform(post(TENDER + "/extractions").header("Authorization", token))
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, token)).isEqualTo("DONE");
        return location;
    }

    /** ID của yêu cầu thứ index (xếp theo trang) trong một lần trích. */
    String requirementId(String location, int index, String token) throws Exception {
        var body = mvc.perform(get(location).header("Authorization", token)).andReturn()
                .getResponse().getContentAsString();
        return JsonPath.read(body, "$.data.requirements[" + index + "].id");
    }

    ResultActions review(String id, String body, String token) throws Exception {
        return mvc.perform(json(patch("/api/v1/requirements/" + id), body).header("Authorization", token));
    }

    /** Đọc lại từ danh sách lần trích, giống lúc người dùng tải lại trang. */
    Map<String, Object> stored(String id, String token) throws Exception {
        var body = mvc.perform(get(TENDER + "/extractions").header("Authorization", token)).andReturn()
                .getResponse().getContentAsString();
        List<Map<String, Object>> found =
                JsonPath.read(body, "$.data[*].requirements[?(@.id == '" + id + "')]");
        assertThat(found).hasSize(1);
        return found.getFirst();
    }

    void assertUntouched(String id, String token) throws Exception {
        assertThat(stored(id, token))
                .containsEntry("name", NAME)
                .containsEntry("condition", CONDITION)
                .containsEntry("page", 1)
                .containsEntry("quote", QUOTE)
                .containsEntry("severity", SEVERITY)
                .containsEntry("field", FIELD)
                .containsEntry("confirmed", false)
                .containsEntry("edited", false)
                .containsEntry("originalName", null)
                .containsEntry("originalCondition", null)
                .containsEntry("originalField", null);
    }

    static String text(String field, String value) {
        return "{\"%s\":\"%s\"}".formatted(field, value);
    }
}
