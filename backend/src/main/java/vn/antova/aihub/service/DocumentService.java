package vn.antova.aihub.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.DocumentPageResponse;
import vn.antova.aihub.dto.DocumentResponse;
import vn.antova.aihub.dto.PageData;
import vn.antova.aihub.entity.TenderDocument;
import vn.antova.aihub.logic.DocumentLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.service.TenderService;

@Service
@Transactional
public class DocumentService {

    private final DocumentLogic documentLogic;
    private final TenderService tenderService;

    public DocumentService(DocumentLogic documentLogic, TenderService tenderService) {
        this.documentLogic = documentLogic;
        this.tenderService = tenderService;
    }

    @Transactional(readOnly = true)
    public DocumentResponse get(CurrentUser user, UUID tenderId) {
        return documentLogic.find(user.companyId(), tenderId)
                .map(DocumentService::toResponse)
                .orElse(new DocumentResponse(0, null));
    }

    @Transactional(readOnly = true)
    public DocumentPageResponse page(CurrentUser user, UUID tenderId, int number) {
        var document = documentLogic.get(user.companyId(), tenderId);
        var page = documentLogic.page(document, number);
        return new DocumentPageResponse(page.page(), page.text(), document.getPageCount());
    }

    public DocumentResponse replace(CurrentUser user, UUID tenderId, String content) {
        var tender = tenderService.get(tenderId);
        return toResponse(documentLogic.replace(user.companyId(), tender.id(), content));
    }

    @Transactional(readOnly = true)
    public List<PageData> pages(CurrentUser user, UUID tenderId) {
        return documentLogic.pages(user.companyId(), tenderId);
    }

    private static DocumentResponse toResponse(TenderDocument d) {
        return new DocumentResponse(d.getPageCount(), d.getUpdatedAt());
    }
}
