package vn.antova;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiClient.ScoreTurnResult;
import vn.antova.common.persistence.AiMode;

/** Hàm dùng chung của test lượt chấm. Không khai thêm bean hay cấu hình. */
abstract class ScoreTurnTestSupport extends RequirementTestSupport {

    static final String REVENUE = "finance.avg_revenue";

    String confirmedRequirement(String token) throws Exception {
        var id = requirementId(extract(token), 0, token);
        review(id, "{\"confirmed\":true}", token).andExpect(status().isOk());
        return id;
    }

    String saveBid(String token) throws Exception {
        var body = mvc.perform(post(TENDER + "/bids").header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "/api/v1/bids/" + JsonPath.read(body, "$.data.id");
    }

    /** Gửi một tin, trả Location của lượt. */
    String send(String bid, String body, String token) throws Exception {
        return mvc.perform(json(bid + "/score-turns", body).header("Authorization", token))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
    }

    ResultActions read(String url, String token) throws Exception {
        return mvc.perform(get(url).header("Authorization", token));
    }

    void aiReplies(ScoreTurnResult result) {
        // doReturn không gọi lại lệnh đã khai trước đó, kể cả khi lệnh đó ném lỗi.
        doReturn(result).when(aiClient).scoreTurn(any(), anyList(), anyList(), anyString());
    }

    static ScoreTurnResult plain(String reply) {
        return new ScoreTurnResult(AiMode.MOCK, reply, null, null);
    }
}
