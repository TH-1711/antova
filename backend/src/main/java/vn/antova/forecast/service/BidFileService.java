package vn.antova.forecast.service;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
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

    public BidFileService(BidLogic bidLogic, BidFileLogic fileLogic) {
        this.bidLogic = bidLogic;
        this.fileLogic = fileLogic;
    }

    @Transactional(readOnly = true)
    public List<BidFileResponse> list(CurrentUser user, UUID bidId) {
        bidLogic.get(user.companyId(), bidId);
        return fileLogic.list(user.companyId(), bidId);
    }

    @Transactional(readOnly = true)
    public List<BidFileHash> hashes(CurrentUser user, UUID bidId) {
        bidLogic.get(user.companyId(), bidId);
        return fileLogic.hashes(user.companyId(), bidId);
    }

    public BidFileResponse upload(CurrentUser user, UUID bidId, String fileName, byte[] content) {
        var bid = bidLogic.lock(user.companyId(), bidId);
        return toResponse(fileLogic.put(bid, user.userId(), fileName, content));
    }

    @Transactional(readOnly = true)
    public BidFileContent download(CurrentUser user, UUID bidId, UUID id) {
        var file = fileLogic.get(user.companyId(), bidId, id);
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
        fileLogic.delete(bidLogic.lock(user.companyId(), bidId), id);
    }

    private static BidFileResponse toResponse(BidFile f) {
        return new BidFileResponse(
                f.getId(), f.getFileName(), f.getContentType(), f.getSizeBytes(), f.getUploadedAt(),
                f.getDossierItemId());
    }
}
