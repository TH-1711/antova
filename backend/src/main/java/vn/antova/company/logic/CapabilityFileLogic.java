package vn.antova.company.logic;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.web.ApiException;
import vn.antova.company.dto.CapabilityFileResponse;
import vn.antova.company.entity.CapabilityFile;
import vn.antova.company.entity.EvidenceFileType;
import vn.antova.company.repo.CapabilityEvidenceRepo;
import vn.antova.company.repo.CapabilityFileRepo;

@Component
@Transactional(propagation = Propagation.MANDATORY)
public class CapabilityFileLogic {

    /** Trùng với spring.servlet.multipart.max-file-size trong application.yml. */
    private static final int MAX_BYTES = 10 * 1024 * 1024;

    private static final int MAX_FILES = 100;
    private static final int MAX_NAME = 200;

    private final CapabilityFileRepo fileRepo;
    private final CapabilityEvidenceRepo evidenceRepo;

    public CapabilityFileLogic(CapabilityFileRepo fileRepo, CapabilityEvidenceRepo evidenceRepo) {
        this.fileRepo = fileRepo;
        this.evidenceRepo = evidenceRepo;
    }

    public CapabilityFile add(UUID companyId, UUID userId, String originalName, byte[] content) {
        checkSize(content);
        var name = cleanName(originalName);
        var type = EvidenceFileType.match(name, content)
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "file_type_not_allowed",
                        "Chỉ nhận file PDF, JPG hoặc PNG có nội dung đúng với đuôi tên."));
        if (fileRepo.countByCompanyId(companyId) >= MAX_FILES) {
            throw new ApiException(HttpStatus.CONFLICT, "file_limit",
                    "Mỗi công ty có tối đa 100 file. Xóa bớt file cũ rồi tải lại.");
        }
        var file = new CapabilityFile(companyId, userId, Instant.now().truncatedTo(ChronoUnit.MICROS));
        file.store(shortenName(name), type.contentType(), content);
        return fileRepo.save(file);
    }

    /** Thông tin mọi file của công ty, mới nhất trước. */
    public List<CapabilityFileResponse> list(UUID companyId) {
        return fileRepo.listInfo(companyId);
    }

    public CapabilityFile get(UUID companyId, UUID id) {
        return fileRepo.findByIdAndCompanyId(id, companyId).orElseThrow(CapabilityFileLogic::notFound);
    }

    /** Phần đọc chữ chỉ nhận PDF, chưa đọc ảnh rời. */
    public CapabilityFile getPdf(UUID companyId, UUID id) {
        var file = get(companyId, id);
        if (!file.getContentType().equals(EvidenceFileType.PDF.contentType())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "file_not_pdf", "Chỉ trích được chỉ số từ file PDF.");
        }
        return file;
    }

    /** Mọi id phải là file của công ty này. */
    public void requireOwned(UUID companyId, Set<UUID> ids) {
        if (!ids.isEmpty() && fileRepo.countByCompanyIdAndIdIn(companyId, ids) != ids.size()) {
            throw notFound();
        }
    }

    public void delete(UUID companyId, UUID id) {
        if (!fileRepo.existsByIdAndCompanyId(id, companyId)) {
            throw notFound();
        }
        if (evidenceRepo.existsByCompanyIdAndFileId(companyId, id)) {
            throw new ApiException(HttpStatus.CONFLICT, "file_in_use",
                    "File đang làm minh chứng. Gỡ khỏi chỉ số rồi mới xóa được.");
        }
        fileRepo.deleteOwned(id, companyId);
    }

    private static void checkSize(byte[] content) {
        if (content.length == 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "file_empty", "File không có nội dung.");
        }
        if (content.length > MAX_BYTES) {
            throw ApiException.fileTooLarge();
        }
    }

    /** Tên chỉ để hiển thị và đặt tên khi tải về: bỏ mọi phần đường dẫn và ký tự điều khiển. */
    private static String cleanName(String originalName) {
        var name = originalName == null ? "" : originalName;
        var base = name.substring(Math.max(name.lastIndexOf('/'), name.lastIndexOf('\\')) + 1);
        return base.replaceAll("\\p{Cc}", "").strip();
    }

    /** Cắt phần tên, giữ đuôi. Không cắt đôi một ký tự nằm trong hai char. */
    private static String shortenName(String name) {
        if (name.length() <= MAX_NAME) {
            return name;
        }
        var extension = name.substring(name.lastIndexOf('.'));
        var end = MAX_NAME - extension.length();
        if (Character.isHighSurrogate(name.charAt(end - 1))) {
            end--;
        }
        return name.substring(0, end) + extension;
    }

    private static ApiException notFound() {
        return ApiException.notFound("Không tìm thấy file.");
    }
}
