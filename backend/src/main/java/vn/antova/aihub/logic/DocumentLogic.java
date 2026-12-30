package vn.antova.aihub.logic;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.PageData;
import vn.antova.aihub.entity.TenderDocument;
import vn.antova.aihub.repo.TenderDocumentRepo;
import vn.antova.common.web.ApiException;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class DocumentLogic {

    private static final String PAGE_BREAK = "\f";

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
        document.replace(clean, pages.size(), Instant.now());
        return documentRepo.save(document);
    }

    public List<PageData> pages(UUID companyId, UUID tenderId) {
        return find(companyId, tenderId).map(d -> splitPages(d.getContent())).orElse(List.of());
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
