package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.persistence.AiMode;

/** REL-02: đi đúng chuỗi API mà nút "Dùng dữ liệu mẫu" gọi, với 5 file mẫu của frontend. */
abstract class SampleFlowTestSupport extends DossierTestSupport {

    static final String SAMPLE_CODE = "IB2500123582";
    static final UUID SAMPLE_TENDER_ID = UUID.fromString("00000000-0000-4000-8000-000000000002");
    static final String SAMPLE_TENDER = "/api/v1/tenders/" + SAMPLE_TENDER_ID;

    static final List<String> BID_FILE_NAMES = List.of(
            "1-don_du_thau.txt", "2-hop_dong_tuong_tu.txt", "3-dang_ky_doanh_nghiep.txt", "4-de_xuat_ky_thuat.txt");

    private static final Path SAMPLE_DIR = Path.of("..", "frontend", "src", "assets", "sample");
    private static final Pattern PAGE_MARKER = Pattern.compile("(?m)^=== Trang (\\d+) ===[ \\t]*\\r?$");

    static byte[] sampleFile(String name) throws IOException {
        return Files.readAllBytes(SAMPLE_DIR.resolve(name));
    }

    /** HSMT mẫu đã đổi dấu "=== Trang N ===" thành ký tự ngắt trang, như frontend làm trước khi PUT. */
    static String pagedHsmt() throws IOException {
        var text = new String(sampleFile("0-HSMT_" + SAMPLE_CODE + ".txt"), StandardCharsets.UTF_8);
        var marker = PAGE_MARKER.matcher(text);
        var out = new StringBuilder();
        var page = 1;
        var from = 0;
        while (marker.find()) {
            out.append(text, from, marker.start());
            var next = Integer.parseInt(marker.group(1));
            out.append("\f".repeat(next - page));
            page = next;
            from = marker.end();
        }
        return out.append(text.substring(from)).toString();
    }

    ResultActions saveSampleDocument(String token) throws Exception {
        var body = new JsonMapper().writeValueAsString(java.util.Map.of("content", pagedHsmt()));
        return mvc.perform(json(put(SAMPLE_TENDER + "/document"), body).header("Authorization", token));
    }

    /** aiClient là mock, nên trả đúng hai yêu cầu mà ai-service/app/requirements/mock.py phải trả. */
    void extractionReturnsTheMock() {
        when(aiClient.extractRequirements(anyString(), anyList())).thenReturn(new ExtractResult(AiMode.MOCK, List.of(
                new ExtractedRequirement("[Mẫu] Giá trị hợp đồng tương tự", ">= 900.000.000 VND", 51,
                        "Có quy mô (giá trị) tối thiểu: 900.000.000 VND", "Gây loại",
                        "similar_contract_value", ">=", new BigDecimal("900000000"), "VND"),
                new ExtractedRequirement("[Mẫu] Hiệu lực bảo lãnh dự thầu", ">= 150 ngày", 23,
                        "Dữ liệu minh họa cho gói " + SAMPLE_CODE, "Gây loại"))));
    }

    /** Lần trích mới nhất đã DONE, trả ID các yêu cầu xếp theo trang. */
    List<String> extractedRequirementIds(String token) throws Exception {
        var deadline = System.nanoTime() + WAIT_CEILING.toNanos();
        while (System.nanoTime() < deadline) {
            var body = read(fetch(SAMPLE_TENDER + "/extractions", token), "$.data");
            var state = (String) JsonPath.read(body, "$[0].status");
            if (!state.equals("PENDING")) {
                assertThat(state).isEqualTo("DONE");
                return JsonPath.read(body, "$[0].requirements[*].id");
            }
            Thread.sleep(50);
        }
        throw new AssertionError("Trích yêu cầu vẫn PENDING");
    }

    /** Chỉ số mẫu chỉ xác nhận được khi có minh chứng PDF, JPG hoặc PNG. */
    String confirmedSampleFact(String token) throws Exception {
        var evidenceId = uploadedId(token, "[Mẫu] hop-dong-tuong-tu.pdf", pdf());
        var body = """
                {"kind":"CONTRACT","name":"[Mẫu] Hợp đồng tương tự","field":"contract.similar_value",
                 "value":720000000,"unit":"VND","evidence":[%s],"missingDocs":[]}
                """.formatted(evidence(evidenceId, 1));
        var id = factId(token, body);
        confirm(id, token).andExpect(status().isOk());
        return id;
    }

    String sampleBid(String token) throws Exception {
        var result = mvc.perform(post(SAMPLE_TENDER + "/bids").header("Authorization", token))
                .andExpect(status().isCreated());
        return "/api/v1/bids/" + read(result, "$.data.id");
    }

    void uploadSampleFiles(String bid, String token) throws Exception {
        for (var name : BID_FILE_NAMES) {
            upload(bid, name, sampleFile(name), token).andExpect(status().isCreated());
        }
    }
}
