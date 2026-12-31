package vn.antova;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;
import vn.antova.common.ai.AiClient.AnswerResult;
import vn.antova.common.ai.AiClient.DraftResult;
import vn.antova.common.ai.AiClient.ExtractResult;
import vn.antova.common.ai.AiClient.ExtractedRequirement;
import vn.antova.common.ai.AiClient.RiskResult;
import vn.antova.common.ai.AiClient.Source;
import vn.antova.common.persistence.AiMode;

/** Hàm dùng chung của các test chạy cả bốn tính năng AI. Không khai thêm bean hay cấu hình. */
abstract class AiFeatureTestSupport extends ApiTestSupport {

    /** Hai công ty được duyệt trong application-test.yml. */
    static final String APPROVED_COMPANY = "00000000-0000-4000-8000-0000000000a1";
    static final String OTHER_APPROVED_COMPANY = "00000000-0000-4000-8000-0000000000a2";
    private static final String QUOTE = "Có quy mô tối thiểu";

    /** Mỗi tính năng AI: đường dẫn sau gói thầu hoặc gói dự thầu, và nội dung gửi. */
    enum Feature {
        EXTRACTION("/extractions", "{}"),
        DRAFT("/drafts", "{\"kind\":\"TECHNICAL\"}"),
        QUESTION("/questions", "{\"text\":\"Cần gì?\"}"),
        RISK_SCAN("/risk-scans", "{}");

        final String path;
        final String body;

        Feature(String path, String body) {
            this.path = path;
            this.body = body;
        }

        String url(String bid) {
            return (this == EXTRACTION ? TENDER : bid) + path;
        }
    }

    /** Người dùng đã đăng nhập, kèm đường dẫn gói dự thầu của họ. */
    record Account(String token, String bid) {}

    @Autowired
    JdbcTemplate jdbc;

    Account newAccount() throws Exception {
        var token = register(newEmail());
        return new Account(token, saveBid(token));
    }

    /** Tài khoản mới của công ty được duyệt. Công ty dùng chung giữa các test nên xóa gói và số lượt cũ. */
    Account approvedAccount(String companyId) throws Exception {
        var email = newEmail();
        register(email);
        jdbc.update("insert into company (id, name) select cast(? as uuid), 'Đã duyệt' "
                + "where not exists (select 1 from company where id = cast(? as uuid))", companyId, companyId);
        jdbc.update("update app_user set company_id = cast(? as uuid) where email = ?", companyId, email);
        jdbc.update("delete from bid where company_id = cast(? as uuid)", companyId);
        jdbc.update("delete from ai_usage where company_id = cast(? as uuid)", companyId);
        var body = mvc.perform(json("/api/v1/auth/login",
                        "{\"email\":\"%s\",\"password\":\"matkhau123\"}".formatted(email)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        var token = "Bearer " + JsonPath.read(body, "$.data.token");
        return new Account(token, saveBid(token));
    }

    ResultActions call(Feature feature, Account account) throws Exception {
        return mvc.perform(json(feature.url(account.bid()), feature.body).header("Authorization", account.token()));
    }

    String run(Feature feature, Account account) throws Exception {
        var location = call(feature, account).andExpect(status().isAccepted())
                .andReturn().getResponse().getHeader("Location");
        assertThat(waitForStatus(location, account.token())).isEqualTo("DONE");
        return location;
    }

    /** Chỉ trả kết quả khi job gửi đúng cờ, nên cờ sai thì lần chạy thất bại. */
    void stubAi(AiMode mode, boolean realAiAllowed) {
        var sources = List.of(new Source(51, QUOTE));
        when(aiClient.extractRequirements(anyString(), anyList(), eq(realAiAllowed))).thenReturn(new ExtractResult(
                mode, List.of(new ExtractedRequirement("Hợp đồng", ">= 900 triệu", 51, QUOTE, "Gây loại"))));
        when(aiClient.writeDraft(anyString(), any(), eq(realAiAllowed)))
                .thenReturn(new DraftResult(mode, "Nội dung", sources));
        when(aiClient.answer(anyString(), any(), anyList(), eq(realAiAllowed)))
                .thenReturn(new AnswerResult(mode, true, "Có", sources));
        when(aiClient.scanRisks(any(), anyList(), anyList(), eq(realAiAllowed)))
                .thenReturn(new RiskResult(mode, List.of()));
    }

    private String saveBid(String owner) throws Exception {
        var body = mvc.perform(post(TENDER + "/bids").header("Authorization", owner))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "/api/v1/bids/" + JsonPath.read(body, "$.data.id");
    }
}
