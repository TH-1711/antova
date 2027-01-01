package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

/** Hàm dùng chung của các test kho năng lực. Không khai thêm bean hay cấu hình. */
abstract class CapabilityTestSupport extends ApiTestSupport {

    static final String CAPABILITIES = "/api/v1/capabilities";
    static final String FILES = CAPABILITIES + "/files";
    static final String FACTS = CAPABILITIES + "/facts";
    static final String FIELD = "company.similar_contract_amount";

    static final byte[] PDF_HEAD = "%PDF-".getBytes(StandardCharsets.US_ASCII);
    static final byte[] JPG_HEAD = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    static final byte[] PNG_HEAD = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    /** Nội dung dài đúng size byte, mở đầu bằng head. */
    static byte[] bytes(byte[] head, int size) {
        var content = new byte[size];
        for (int i = 0; i < size; i++) {
            content[i] = (byte) (i % 251);
        }
        System.arraycopy(head, 0, content, 0, Math.min(head.length, size));
        return content;
    }

    static byte[] pdf() {
        return bytes(PDF_HEAD, 64);
    }

    ResultActions upload(String token, String fileName, byte[] content) throws Exception {
        var file = new MockMultipartFile("file", fileName, "application/octet-stream", content);
        return mvc.perform(multipart(FILES).file(file).header("Authorization", token));
    }

    String uploadedId(String token, String fileName, byte[] content) throws Exception {
        return read(upload(token, fileName, content).andExpect(status().isCreated()), "$.data.id");
    }

    ResultActions fetch(String url, String token) throws Exception {
        return mvc.perform(get(url).header("Authorization", token));
    }

    ResultActions remove(String url, String token) throws Exception {
        return mvc.perform(delete(url).header("Authorization", token));
    }

    ResultActions createFact(String token, String body) throws Exception {
        return mvc.perform(json(FACTS, body).header("Authorization", token));
    }

    String factId(String token, String body) throws Exception {
        return read(createFact(token, body).andExpect(status().isCreated()), "$.data.id");
    }

    ResultActions putFact(String id, String body, String token) throws Exception {
        return mvc.perform(json(put(FACTS + "/" + id), body).header("Authorization", token));
    }

    ResultActions confirm(String id, String token) throws Exception {
        return mvc.perform(post(FACTS + "/" + id + "/confirmation").header("Authorization", token));
    }

    /** Tạo mục bằng endpoint cũ (chưa có field), trả id. */
    String oldItemId(String token, String kind, String name) throws Exception {
        var request = json(CAPABILITIES + "?kind=" + kind, "{\"name\":\"%s\"}".formatted(name));
        return read(mvc.perform(request.header("Authorization", token)).andExpect(status().isCreated()), "$.data.id");
    }

    static <T> T read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    /** Một chỉ số hợp lệ; giá trị của map là JSON thô để test thay từng ô. */
    static Map<String, String> validFact() {
        var fact = new LinkedHashMap<String, String>();
        fact.put("kind", quoted("CONTRACT"));
        fact.put("name", quoted("Hợp đồng 2025"));
        fact.put("field", quoted(FIELD));
        fact.put("value", "1200000000");
        return fact;
    }

    static String toJson(Map<String, String> fact) {
        return fact.entrySet().stream()
                .map(e -> quoted(e.getKey()) + ":" + e.getValue())
                .collect(Collectors.joining(",", "{", "}"));
    }

    static String factWith(String key, String rawJson) {
        var fact = validFact();
        fact.put(key, rawJson);
        return toJson(fact);
    }

    static String quoted(String text) {
        return "\"" + text + "\"";
    }

    static String evidence(String fileId, Integer page) {
        return "{\"fileId\":\"%s\",\"page\":%s}".formatted(fileId, page);
    }

    static String array(String... items) {
        return "[" + String.join(",", items) + "]";
    }
}
