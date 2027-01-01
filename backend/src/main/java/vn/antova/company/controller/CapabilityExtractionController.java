package vn.antova.company.controller;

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
import vn.antova.company.dto.CapabilityExtractionResponse;
import vn.antova.company.service.CapabilityFileService;

/** Trích chỉ số trả kết quả ngay: service đọc file xong thì controller mới gọi ai-service, ngoài transaction. */
@RestController
@RequestMapping("/api/v1/capabilities/files/{id}/extractions")
public class CapabilityExtractionController {

    private final CapabilityFileService fileService;
    private final AiClient aiClient;

    public CapabilityExtractionController(CapabilityFileService fileService, AiClient aiClient) {
        this.fileService = fileService;
        this.aiClient = aiClient;
    }

    @PostMapping
    public DataResponse<CapabilityExtractionResponse> create(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var content = fileService.pdfContent(CurrentUser.from(jwt), id);
        var document = aiClient.readPdf(content);
        var result = aiClient.extractFacts(document.pages());
        var facts = result.facts().stream()
                .map(f -> new CapabilityExtractionResponse.Proposal(
                        f.field(), f.name(), f.value(), f.unit(), f.page(), f.quote(), f.scanned()))
                .toList();
        var unread = document.unreadPages().stream().map(AiClient.PdfUnread::page).toList();
        return new DataResponse<>(new CapabilityExtractionResponse(result.mode(), facts, result.dropped(), unread));
    }
}
