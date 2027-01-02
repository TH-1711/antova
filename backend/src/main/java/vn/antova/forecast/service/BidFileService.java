package vn.antova.forecast.service;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.antova.common.web.ApiException;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.common.security.CurrentUser;
import vn.antova.forecast.dto.BidFileContent;
import vn.antova.forecast.dto.BidFileHash;
import vn.antova.forecast.dto.BidFileResponse;
import vn.antova.forecast.entity.BidFile;
import vn.antova.forecast.logic.BidFileLogic;
import vn.antova.forecast.logic.BidLogic;

@Service
@Transactional
public class BidFileService {

    private final BidLogic bidLogic;
    private final BidFileLogic fileLogic;
    private final PriceAccessService accessService;

    public BidFileService(BidLogic bidLogic, BidFileLogic fileLogic, PriceAccessService accessService) {
        this.bidLogic = bidLogic;
        this.fileLogic = fileLogic;
        this.accessService = accessService;
    }

    @Transactional(readOnly = true)
    public List<BidFileResponse> list(CurrentUser user, UUID bidId) {
        bidLogic.get(user.companyId(), bidId);
        var files = fileLogic.list(user.companyId(), bidId);
        if (accessService.canView(user, bidId)) {
            return files;
        }
        return files.stream().map(f -> f.price() ? hidden(f) : f).toList();
    }

    @Transactional(readOnly = true)
    public List<BidFileHash> hashes(CurrentUser user, UUID bidId) {
        bidLogic.get(user.companyId(), bidId);
        return fileLogic.hashes(user.companyId(), bidId);
    }

    public BidFileResponse upload(CurrentUser user, UUID bidId, String fileName, byte[] content) {
        var bid = bidLogic.lock(user.companyId(), bidId);
        var canSee = accessService.canView(user, bidId);
        return toResponse(fileLogic.put(bid, user.userId(), fileName, content, canSee));
    }

    /** Tải vào mục bảng giá. */
    public BidFileResponse uploadPrice(CurrentUser user, UUID bidId, String fileName, byte[] content) {
        if (!accessService.canView(user, bidId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "price_hidden", "Bạn không có quyền xem giá của gói này.");
        }
        var bid = bidLogic.lock(user.companyId(), bidId);
        var file = fileLogic.put(bid, user.userId(), fileName, content, true);
        file.markPrice();
        return toResponse(file);
    }

    @Transactional(readOnly = true)
    public BidFileContent download(CurrentUser user, UUID bidId, UUID id) {
        var file = fileLogic.get(user.companyId(), bidId, id);
        fileLogic.requirePriceAccess(file, accessService.canView(user, bidId));
        return new BidFileContent(file.getFileName(), file.getContentType(), file.getContent());
    }

    public BidFileResponse attach(CurrentUser user, UUID bidId, String fileName, byte[] content) {
        var bid = bidLogic.lock(user.companyId(), bidId);
        return toResponse(fileLogic.attach(bid, user.userId(), fileName, content));
    }

    @Transactional(readOnly = true)
    public BidFileContent attachment(CurrentUser user, UUID bidId, UUID id) {
        var file = fileLogic.attachment(user.companyId(), bidId, id);
        return new BidFileContent(file.getFileName(), file.getContentType(), file.getContent());
    }

    /** Người gọi đã kiểm mục thuộc đúng gói. */
    public void place(CurrentUser user, UUID bidId, UUID fileId, UUID itemId) {
        bidLogic.lock(user.companyId(), bidId);
        fileLogic.get(user.companyId(), bidId, fileId).place(itemId);
    }

    public void delete(CurrentUser user, UUID bidId, UUID id) {
        var canSee = accessService.canView(user, bidId);
        fileLogic.delete(bidLogic.lock(user.companyId(), bidId), id, canSee);
    }

    /** Người không có quyền chỉ biết là đã có bảng giá. */
    private static BidFileResponse hidden(BidFileResponse file) {
        return new BidFileResponse(file.id(), "Đã có bảng giá, bạn không có quyền xem", file.contentType(), 0,
                file.uploadedAt(), file.dossierItemId(), true);
    }

    private static BidFileResponse toResponse(BidFile f) {
        return new BidFileResponse(
                f.getId(), f.getFileName(), f.getContentType(), f.getSizeBytes(), f.getUploadedAt(),
                f.getDossierItemId(), f.isPrice());
    }
}
