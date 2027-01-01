package vn.antova.aihub.service;

import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.DocumentPageResponse;
import vn.antova.aihub.dto.DocumentResponse;
import vn.antova.aihub.dto.DocumentSaved;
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

    private final ApplicationEventPublisher events;

    public DocumentService(
            DocumentLogic documentLogic, TenderService tenderService, ApplicationEventPublisher events) {
        this.documentLogic = documentLogic;
        this.tenderService = tenderService;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public DocumentResponse get(CurrentUser user, UUID tenderId) {
        return documentLogic.find(user.companyId(), tenderId)
                .map(this::toResponse)
                .orElse(new DocumentResponse(0, null, null, null, null, null));
    }

    @Transactional(readOnly = true)
    public DocumentPageResponse page(CurrentUser user, UUID tenderId, int number) {
        var document = documentLogic.get(user.companyId(), tenderId);
        var page = documentLogic.page(document, number);
        return new DocumentPageResponse(page.page(), page.text(), document.getPageCount());
    }

    public DocumentResponse replace(CurrentUser user, UUID tenderId, String content) {
        var tender = tenderService.get(tenderId);
        var document = documentLogic.replace(user.companyId(), tender.id(), content);
        events.publishEvent(new DocumentSaved(
                user.companyId(), tender.id(), document.getUpdatedAt(),
                documentLogic.pages(user.companyId(), tender.id())));
        return toResponse(document);
    }

    /** Job gọi khi AI lập chỉ mục xong. */
    public void indexed(DocumentSaved saved, Integer clauses, Integer links) {
        documentLogic.indexed(saved, clauses, links);
    }

    /** Job gọi khi lập chỉ mục lỗi. reason trống khi không có lời giải thích từ dịch vụ AI. */
    public void indexFailed(DocumentSaved saved, String reason) {
        documentLogic.indexFailed(saved, reason);
    }

    @Transactional(readOnly = true)
    public List<PageData> pages(CurrentUser user, UUID tenderId) {
        return documentLogic.pages(user.companyId(), tenderId);
    }

    /** Nội dung gốc, dấu ngắt trang còn nguyên. */
    @Transactional(readOnly = true)
    public String content(CurrentUser user, UUID tenderId) {
        return documentLogic.find(user.companyId(), tenderId).map(TenderDocument::getContent).orElse(null);
    }

    private DocumentResponse toResponse(TenderDocument d) {
        var status = documentLogic.indexStatusOf(d);
        return new DocumentResponse(
                d.getPageCount(), d.getUpdatedAt(), status == null ? null : status.name(),
                d.getClauseCount(), d.getLinkCount(),
                documentLogic.indexFailureReasonOf(d));
    }
}
