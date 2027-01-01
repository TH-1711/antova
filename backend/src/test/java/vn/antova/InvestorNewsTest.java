package vn.antova;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import vn.antova.common.ai.AiClient.NewsItem;
import vn.antova.common.ai.AiClient.NewsResult;
import vn.antova.common.ai.AiException;
import vn.antova.common.persistence.AiMode;

/** Tin về chủ đầu tư trên màn Radar: lấy theo gói của chính công ty, không lưu lại. */
class InvestorNewsTest extends ApiTestSupport {

    private static final Instant DAY = Instant.parse("2026-12-31T15:18:13Z");

    @Test
    void timTinTheoChuDauTuCuaGoi() throws Exception {
        var token = register(newEmail());
        var item = new NewsItem("Hủy thầu", "https://baodauthau.vn/a.html", DAY, "INVESTOR", "CANCELLED", "bị hủy");
        var unlabelled = new NewsItem("Tin khác", "https://baodauthau.vn/b.html", DAY, "PROVINCE", null, null);
        when(aiClient.findNews("Trung tâm Công nghệ thông tin", "Hà Nội"))
                .thenReturn(new NewsResult(AiMode.API, List.of(item, unlabelled), 100, DAY, DAY));

        mvc.perform(post(bid(token) + "/investor-news").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiMode").value("API"))
                .andExpect(jsonPath("$.data.investor").value("Trung tâm Công nghệ thông tin"))
                .andExpect(jsonPath("$.data.items[0].label").value("CANCELLED"))
                .andExpect(jsonPath("$.data.items[0].publishedAt").value("2026-12-31T15:18:13Z"))
                .andExpect(jsonPath("$.data.scanned").value(100))
                .andExpect(jsonPath("$.data.items[1].title").value("Tin khác"))
                .andExpect(jsonPath("$.data.items[1].label").isEmpty());
    }

    @Test
    void goiCuaCongTyKhacLa404VaKhongGoiAi() throws Exception {
        var bid = bid(register(newEmail()));

        mvc.perform(post(bid + "/investor-news").header("Authorization", register(newEmail())))
                .andExpect(status().isNotFound());

        verify(aiClient, never()).findNews(any(), any());
    }

    @Test
    void nguonTinLoiThiNguoiDungThayLyDo() throws Exception {
        var token = register(newEmail());
        when(aiClient.findNews(any(), any()))
                .thenThrow(new AiException("Chưa đọc được tin từ Báo Đấu thầu.", null, false));

        mvc.perform(post(bid(token) + "/investor-news").header("Authorization", token))
                .andExpect(status().is5xxServerError())
                .andExpect(jsonPath("$.error.message").value("Chưa đọc được tin từ Báo Đấu thầu."));
    }

    private String bid(String token) throws Exception {
        var body = mvc.perform(post(TENDER + "/bids").header("Authorization", token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return "/api/v1/bids/" + JsonPath.read(body, "$.data.id");
    }
}
