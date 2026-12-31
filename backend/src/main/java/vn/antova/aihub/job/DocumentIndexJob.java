package vn.antova.aihub.job;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import vn.antova.aihub.dto.DocumentSaved;
import vn.antova.aihub.service.DocumentService;
import vn.antova.common.ai.AiClient;
import vn.antova.common.ai.AiException;

/** Nhờ AI lập chỉ mục HSMT vừa nạp, ngoài transaction. Lỗi ở đây không ảnh hưởng tới bản đã lưu. */
@Component
public class DocumentIndexJob {

    private static final Logger LOG = LoggerFactory.getLogger(DocumentIndexJob.class);

    private final AiClient aiClient;
    private final DocumentService documentService;

    public DocumentIndexJob(AiClient aiClient, DocumentService documentService) {
        this.aiClient = aiClient;
        this.documentService = documentService;
    }

    // AI khóa chỉ mục theo nội dung trang, chỉ dùng cho câu hỏi kèm đúng trang đó, nên request cũ tới muộn vô hại.
    @Async
    @TransactionalEventListener
    public void run(DocumentSaved event) {
        try {
            var result = aiClient.indexDocument(event.companyId(), event.tenderId(), event.pages());
            documentService.indexed(event, result.clauses(), result.links());
        } catch (AiException e) {
            LOG.warn("Lập chỉ mục HSMT của gói {} thất bại: {}", event.tenderId(), e.getMessage());
            documentService.indexFailed(event, e.getMessage());
        } catch (RuntimeException e) {
            LOG.warn("Lập chỉ mục HSMT của gói {} thất bại", event.tenderId(), e);
            documentService.indexFailed(event, null);
        }
    }
}
