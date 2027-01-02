package vn.antova.forecast.logic;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.common.text.Hashes;
import vn.antova.forecast.dto.BidFileHash;
import vn.antova.forecast.dto.BidFileResponse;
import vn.antova.forecast.entity.Bid;
import vn.antova.forecast.entity.BidFile;
import vn.antova.forecast.entity.BidFileType;
import vn.antova.forecast.repo.BidFileRepo;

/** Quy tắc của file hồ sơ. Hồ sơ đã nộp hoặc đang khóa thì không thêm, không thay, không xóa. */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class BidFileLogic {

    /** Trùng với spring.servlet.multipart.max-file-size trong application.yml. */
    private static final int MAX_BYTES = 10 * 1024 * 1024;

    private static final int MAX_FILES = 50;
    private static final int MAX_NAME = 200;

    private final BidFileRepo fileRepo;
    private final DossierLockLogic lockLogic;

    public BidFileLogic(BidFileRepo fileRepo, DossierLockLogic lockLogic) {
        this.fileRepo = fileRepo;
        this.lockLogic = lockLogic;
    }

    /** Trùng tên thì thay file cũ. Người gọi phải khóa dòng bid trước, để hai lần tải không chen nhau. */
    public BidFile put(Bid bid, UUID userId, String originalName, byte[] content, boolean canSeePrice) {
        requireOpen(bid);
        checkSize(content);
        var name = cleanName(originalName);
        var type = BidFileType.match(name, content)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "file_type_not_allowed",
                        "Chỉ nhận file PDF, JPG, PNG hoặc TXT (UTF-8) có nội dung đúng với đuôi tên."));
        var file = fileRepo
                .findByCompanyIdAndBidIdAndPurposeAndFileName(bid.getCompanyId(), bid.getId(), "DOSSIER", name)
                .orElseGet(() -> newFile(bid, name));
        requirePriceAccess(file, canSeePrice);
        file.store(type.contentType(), content, userId, Instant.now().truncatedTo(ChronoUnit.MICROS));
        return fileRepo.save(file);
    }

    /** File kèm câu trả lời: chỉ PDF, TXT. Trùng tên thì thêm số, không đè file của câu trả lời khác. */
    public BidFile attach(Bid bid, UUID userId, String originalName, byte[] content) {
        requireOpen(bid);
        checkSize(content);
        var name = cleanName(originalName);
        var type = BidFileType.match(name, content)
                .filter(t -> t.contentType().startsWith("text/") || t.contentType().equals("application/pdf"))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "file_type_not_allowed",
                        "Chỉ nhận file PDF hoặc TXT (UTF-8) có nội dung đúng với đuôi tên."));
        var file = BidFile.answer(bid.getCompanyId(), bid.getId(), freeName(bid, name));
        file.store(type.contentType(), content, userId, Instant.now().truncatedTo(ChronoUnit.MICROS));
        return fileRepo.save(file);
    }

    public BidFile attachment(UUID companyId, UUID bidId, UUID id) {
        return fileRepo.findByIdAndCompanyIdAndBidIdAndPurpose(id, companyId, bidId, "ANSWER")
                .orElseThrow(BidFileLogic::notFound);
    }

    private String freeName(Bid bid, String name) {
        var dot = name.lastIndexOf('.');
        var candidate = name;
        for (var n = 2; fileRepo.findByCompanyIdAndBidIdAndPurposeAndFileName(
                bid.getCompanyId(), bid.getId(), "ANSWER", candidate).isPresent(); n++) {
            candidate = dot < 0 ? name + " (" + n + ")" : name.substring(0, dot) + " (" + n + ")" + name.substring(dot);
        }
        return candidate;
    }

    public List<BidFileResponse> list(UUID companyId, UUID bidId) {
        return fileRepo.listInfo(companyId, bidId);
    }

    /** File cũ chưa lưu mã băm thì tính từ nội dung. */
    public List<BidFileHash> hashes(UUID companyId, UUID bidId) {
        var prices = fileRepo.listInfo(companyId, bidId).stream()
                .filter(BidFileResponse::price)
                .map(BidFileResponse::id)
                .toList();
        return fileRepo.listHashes(companyId, bidId).stream()
                .map(f -> f.sha256() != null ? f : hashNow(companyId, bidId, f))
                .map(f -> prices.contains(f.id())
                        ? new BidFileHash(f.id(), priceName(prices.indexOf(f.id()), f.fileName()), f.sha256())
                        : f)
                .toList();
    }

    private static String priceName(int index, String fileName) {
        var dot = fileName.lastIndexOf('.');
        return "bang-gia-" + (index + 1) + (dot < 0 ? "" : fileName.substring(dot).toLowerCase(Locale.ROOT));
    }

    private BidFileHash hashNow(UUID companyId, UUID bidId, BidFileHash file) {
        var content = get(companyId, bidId, file.id()).getContent();
        return new BidFileHash(file.id(), file.fileName(), Hashes.sha256(content));
    }

    public BidFile get(UUID companyId, UUID bidId, UUID id) {
        return fileRepo.findByIdAndCompanyIdAndBidIdAndPurpose(id, companyId, bidId, "DOSSIER")
                .orElseThrow(BidFileLogic::notFound);
    }

    public void delete(Bid bid, UUID id, boolean canSeePrice) {
        requireOpen(bid);
        requirePriceAccess(get(bid.getCompanyId(), bid.getId(), id), canSeePrice);
        if (fileRepo.deleteOwned(id, bid.getCompanyId(), bid.getId()) == 0) {
            throw notFound();
        }
    }

    public void requirePriceAccess(BidFile file, boolean canSeePrice) {
        if (file.isPrice() && !canSeePrice) {
            throw new ApiException(HttpStatus.FORBIDDEN, "price_hidden", "Bạn không có quyền xem giá của gói này.");
        }
    }

    private BidFile newFile(Bid bid, String name) {
        if (fileRepo.countByCompanyIdAndBidIdAndPurpose(bid.getCompanyId(), bid.getId(), "DOSSIER") >= MAX_FILES) {
            throw new ApiException(HttpStatus.CONFLICT, "file_limit",
                    "Mỗi hồ sơ có tối đa 50 file. Xóa bớt file cũ rồi tải lại.");
        }
        return new BidFile(bid.getCompanyId(), bid.getId(), name);
    }

    private void requireOpen(Bid bid) {
        lockLogic.requireUnlocked(bid);
        if (bid.getStatus().locksDossier()) {
            throw new ApiException(HttpStatus.CONFLICT, "dossier_locked",
                    "Hồ sơ đã nộp nên đã khóa. Chuyển gói về đang soạn rồi mới sửa được.");
        }
    }

    private static void checkSize(byte[] content) {
        if (content.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "file_empty", "File không có nội dung.");
        }
        if (content.length > MAX_BYTES) {
            throw ApiException.fileTooLarge();
        }
    }

    /** Tên chỉ để hiển thị và đặt tên khi tải về: bỏ đường dẫn và ký tự điều khiển, cắt phần tên quá dài. */
    private static String cleanName(String originalName) {
        var raw = originalName == null ? "" : originalName;
        var name = raw.substring(Math.max(raw.lastIndexOf('/'), raw.lastIndexOf('\\')) + 1)
                .replaceAll("\\p{Cc}", "")
                .strip();
        if (name.length() <= MAX_NAME) {
            return name;
        }
        var extension = name.substring(Math.max(name.lastIndexOf('.'), name.length() - 10));
        var end = MAX_NAME - extension.length();
        // Không cắt đôi một ký tự nằm trong hai char.
        if (Character.isHighSurrogate(name.charAt(end - 1))) {
            end--;
        }
        return name.substring(0, end) + extension;
    }

    private static ApiException notFound() {
        return ApiException.notFound("Không tìm thấy file.");
    }
}
