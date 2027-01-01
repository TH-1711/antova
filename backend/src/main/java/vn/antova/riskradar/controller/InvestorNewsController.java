package vn.antova.riskradar.controller;

import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.antova.common.ai.AiClient;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.DataResponse;
import vn.antova.riskradar.dto.InvestorNewsResponse;
import vn.antova.riskradar.service.InvestorNewsService;

/** Tìm tin trả kết quả ngay: service đọc gói xong thì controller mới gọi ai-service, ngoài transaction. */
@RestController
@RequestMapping("/api/v1/bids/{bidId}/investor-news")
public class InvestorNewsController {

    private final InvestorNewsService newsService;
    private final AiClient aiClient;

    public InvestorNewsController(InvestorNewsService newsService, AiClient aiClient) {
        this.newsService = newsService;
        this.aiClient = aiClient;
    }

    /** POST vì mỗi lần gọi là một lượt AI. */
    @PostMapping
    public DataResponse<InvestorNewsResponse> create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID bidId) {
        var tender = newsService.tender(CurrentUser.from(jwt), bidId);
        var news = aiClient.findNews(tender.investor(), tender.province());
        var items = news.items().stream()
                .map(n -> new InvestorNewsResponse.Item(
                        n.title(), n.url(), n.publishedAt(), n.mention(), n.label(), n.quote()))
                .toList();
        return new DataResponse<>(new InvestorNewsResponse(
                news.mode(), tender.investor(), tender.province(), items, news.scanned(), news.since(), news.until()));
    }
}
