package vn.antova;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

abstract class DossierTestSupport extends RoleTestSupport {

    String saveBid(String token) throws Exception {
        var body = mvc.perform(post(TENDER + "/bids").header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "/api/v1/bids/" + JsonPath.read(body, "$.data.id");
    }

    ResultActions move(String bid, String to, String token) throws Exception {
        var body = "{\"status\":\"%s\"}".formatted(to);
        return mvc.perform(json(patch(bid), body).header("Authorization", token)).andExpect(status().isOk());
    }

    ResultActions upload(String bid, String name, byte[] content, String token) throws Exception {
        var file = new MockMultipartFile("file", name, "application/octet-stream", content);
        return mvc.perform(multipart(bid + "/files").file(file).header("Authorization", token));
    }

    ResultActions read(String url, String token) throws Exception {
        return mvc.perform(get(url).header("Authorization", token));
    }

    static byte[] text(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }
}
