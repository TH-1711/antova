package vn.antova.aihub.logic;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.DocumentSaved;
import vn.antova.aihub.dto.PageData;
import vn.antova.aihub.entity.IndexStatus;
import vn.antova.aihub.entity.TenderDocument;
import vn.antova.aihub.repo.TenderDocumentRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DocumentLogic {

    private static final String PAGE_BREAK = "\f";

    /** Quá thời gian này mà vẫn PENDING thì job đã chết, ví dụ backend tắt giữa chừng. */
    private static final Duration INDEX_STALE_AFTER = Duration.ofMinutes(5);

    private static final String INDEX_FAILED = "Chưa lập được chỉ mục cho HSMT.";

    private static final String INDEX_INTERRUPTED = "Lập chỉ mục HSMT bị gián đoạn. Nạp lại HSMT để lập lại.";

    private final TenderDocumentRepo documentRepo;

    public DocumentLogic(TenderDocumentRepo documentRepo) {
        this.documentRepo = documentRepo;
    }

    public Optional<TenderDocument> find(UUID companyId, UUID tenderId) {
        return documentRepo.findByCompanyIdAndTenderId(companyId, tenderId);
    }

    public TenderDocument get(UUID companyId, UUID tenderId) {
        return find(companyId, tenderId).orElseThrow(() -> ApiException.notFound(
                "Chưa nạp HSMT cho gói thầu này. Nạp HSMT ở trang chi tiết gói thầu."));
    }

    /** Trang trắng và số trang ngoài khoảng đều coi là không có. */
    public PageData page(TenderDocument document, int number) {
        return splitPages(document.getContent()).stream()
                .filter(p -> p.page() == number)
                .findFirst()
                .orElseThrow(() -> ApiException.notFound(
                        "HSMT đã nạp không có trang %d. Nạp lại HSMT ở trang chi tiết gói thầu.".formatted(number)));
    }

    public TenderDocument replace(UUID companyId, UUID tenderId, String content) {
        // PostgreSQL không lưu được ký tự NUL, mà file xuất từ PDF đôi khi có.
        var clean = content.replace("\0", "");
        var pages = splitPages(clean);
        if (pages.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "empty_document", "HSMT không có trang nào có chữ.");
        }
        var document = find(companyId, tenderId).orElseGet(() -> new TenderDocument(companyId, tenderId));
        // Database giữ tới micro giây. Cắt trước để version trong sự kiện khớp đúng giá trị đã lưu.
        document.replace(clean, pages.size(), Instant.now().truncatedTo(ChronoUnit.MICROS));
        return documentRepo.save(document);
    }

    public List<PageData> pages(UUID companyId, UUID tenderId) {
        return find(companyId, tenderId).map(d -> splitPages(d.getContent())).orElse(List.of());
    }

    public void indexed(DocumentSaved saved, Integer clauses, Integer links) {
        if (!isCount(clauses) || !isCount(links)) {
            indexFailed(saved, "Dịch vụ AI trả số liệu chỉ mục không hợp lệ.");
            return;
        }
        documentRepo.saveIndexOutcome(saved.companyId(), saved.tenderId(), saved.version(),
                IndexStatus.DONE, null, clauses, links);
    }

    public void indexFailed(DocumentSaved saved, String reason) {
        documentRepo.saveIndexOutcome(saved.companyId(), saved.tenderId(), saved.version(),
                IndexStatus.FAILED, reason == null ? INDEX_FAILED : reason, null, null);
    }

    /** PENDING quá lâu được báo là FAILED, để giao diện không chờ mãi. Nạp lại HSMT thì lập lại. */
    public IndexStatus indexStatusOf(TenderDocument document) {
        return isStale(document) ? IndexStatus.FAILED : document.getIndexStatus();
    }

    /** Trống khi không FAILED. */
    public String indexFailureReasonOf(TenderDocument document) {
        return isStale(document) ? INDEX_INTERRUPTED : document.getIndexFailureReason();
    }

    private static boolean isStale(TenderDocument document) {
        return document.getIndexStatus() == IndexStatus.PENDING
                && document.getUpdatedAt().isBefore(Instant.now().minus(INDEX_STALE_AFTER));
    }

    private static boolean isCount(Integer count) {
        return count != null && count >= 0;
    }

    /** Bỏ trang trắng nhưng giữ nguyên số của các trang sau nó. */
    static List<PageData> splitPages(String content) {
        var parts = content.split(PAGE_BREAK, -1);
        return IntStream.range(0, parts.length)
                .filter(i -> !parts[i].isBlank())
                .mapToObj(i -> new PageData(i + 1, parts[i].strip()))
                .toList();
    }
}
