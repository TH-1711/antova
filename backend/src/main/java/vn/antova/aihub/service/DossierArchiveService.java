package vn.antova.aihub.service;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Set;
import java.util.stream.Collectors;
import vn.antova.forecast.dto.BidFileResponse;
import vn.antova.forecast.service.PriceAccessService;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;
import vn.antova.aihub.dto.DossierArchive;
import vn.antova.aihub.dto.DossierManifest;
import vn.antova.aihub.logic.DraftLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.text.Hashes;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.BidFileService;
import vn.antova.forecast.service.DossierLockService;

/** Dựng zip theo đúng danh sách đã lưu lúc khóa. Nội dung không khớp mã băm thì không phát. */
@Service
@Transactional(readOnly = true)
public class DossierArchiveService {

    private static final String MANIFEST_PATH = "muc-luc.json";

    private final DraftLogic draftLogic;
    private final ManifestService manifestService;
    private final DossierLockService lockService;
    private final BidFileService fileService;
    private final JsonMapper mapper;
    private final PriceAccessService accessService;

    public DossierArchiveService(
            DraftLogic draftLogic,
            ManifestService manifestService,
            DossierLockService lockService,
            BidFileService fileService,
            JsonMapper mapper,
            PriceAccessService accessService) {
        this.draftLogic = draftLogic;
        this.manifestService = manifestService;
        this.lockService = lockService;
        this.fileService = fileService;
        this.mapper = mapper;
        this.accessService = accessService;
    }

    /** Kiểm xong mọi thứ nằm trong database trước khi byte đầu tiên được gửi đi. */
    public DossierArchive open(CurrentUser user, UUID bidId) {
        var lock = lockService.history(user, bidId).stream()
                .filter(l -> l.unlockedAt() == null)
                .findFirst()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.CONFLICT, "dossier_not_locked", "Khóa hồ sơ rồi mới tải được bộ hồ sơ."));
        var manifest = mapper.readValue(lock.manifest(), DossierManifest.class);
        var hidden = hiddenPrices(user, bidId);
        var items = new ArrayList<>(manifest.entries().stream()
                .filter(e -> e.fileId() == null || !hidden.contains(e.fileId()))
                .map(e -> new DossierArchive.Item(e, e.fileId() == null ? storedContent(user, bidId, e) : null))
                .toList());
        if (manifest.entries().stream().anyMatch(e -> e.fileId() != null && hidden.contains(e.fileId()))) {
            var note = "Bộ này thiếu bảng giá vì bạn không có quyền xem giá của gói.";
            var entry = new DossierManifest.Entry("tep-dinh-kem/thieu-bang-gia.txt", "", null, null, null);
            items.add(new DossierArchive.Item(entry, note.getBytes(StandardCharsets.UTF_8)));
        }
        return new DossierArchive(bidId, "ho-so-v%d.zip".formatted(lock.version()), lock.manifest(), items);
    }

    private Set<UUID> hiddenPrices(CurrentUser user, UUID bidId) {
        if (accessService.canView(user, bidId)) {
            return Set.of();
        }
        return fileService.list(user, bidId).stream()
                .filter(BidFileResponse::price)
                .map(BidFileResponse::id)
                .collect(Collectors.toSet());
    }

    /** Không mở transaction quanh việc gửi qua mạng. Mỗi file được đọc trong transaction riêng. */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void write(CurrentUser user, DossierArchive archive, OutputStream out) throws IOException {
        try (var zip = new ZipOutputStream(out, StandardCharsets.UTF_8)) {
            for (var item : archive.items()) {
                var content = item.content() != null ? item.content() : attachment(user, archive.bidId(), item.entry());
                add(zip, item.entry().path(), content);
            }
            add(zip, MANIFEST_PATH, archive.manifest().getBytes(StandardCharsets.UTF_8));
        }
    }

    private byte[] storedContent(CurrentUser user, UUID bidId, DossierManifest.Entry entry) {
        var content = entry.draftId() != null
                ? draftLogic.get(user.companyId(), entry.draftId()).getContent().getBytes(StandardCharsets.UTF_8)
                : manifestService.scoreFile(user, bidId).orElse(new byte[0]);
        return checked(entry, content);
    }

    private byte[] attachment(CurrentUser user, UUID bidId, DossierManifest.Entry entry) {
        return checked(entry, fileService.download(user, bidId, entry.fileId()).content());
    }

    private static byte[] checked(DossierManifest.Entry entry, byte[] content) {
        if (!Hashes.sha256(content).equals(entry.sha256())) {
            throw new ApiException(HttpStatus.CONFLICT, "archive_mismatch",
                    "Nội dung hồ sơ không còn khớp mã băm lúc khóa. Mở khóa, duyệt và khóa lại.");
        }
        return content;
    }

    private static void add(ZipOutputStream zip, String path, byte[] content) throws IOException {
        zip.putNextEntry(new ZipEntry(path));
        zip.write(content);
        zip.closeEntry();
    }
}
