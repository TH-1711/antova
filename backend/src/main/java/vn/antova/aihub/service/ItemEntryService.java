package vn.antova.aihub.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.PickedDraft;
import vn.antova.aihub.entity.Draft;
import vn.antova.aihub.entity.DraftReview;
import vn.antova.aihub.entity.DossierItem;
import vn.antova.aihub.logic.DossierItemLogic;
import vn.antova.aihub.logic.DraftLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.BidFileService;

/** Bản nháp nào vào hồ sơ khi gói có danh mục. Mục bắt buộc thiếu cả bản nháp lẫn file thì 409. */
@Service
@Transactional(readOnly = true)
public class ItemEntryService {

    private final DossierItemLogic itemLogic;
    private final DraftLogic draftLogic;
    private final BidFileService fileService;

    public ItemEntryService(DossierItemLogic itemLogic, DraftLogic draftLogic, BidFileService fileService) {
        this.itemLogic = itemLogic;
        this.draftLogic = draftLogic;
        this.fileService = fileService;
    }

    /** Trống khi gói không dùng danh mục. */
    Optional<List<PickedDraft>> drafts(CurrentUser user, UUID bidId) {
        var items = itemLogic.list(user.companyId(), bidId);
        if (items.isEmpty()) {
            return Optional.empty();
        }
        var files = fileService.list(user, bidId);
        var picked = new ArrayList<PickedDraft>();
        var missing = new ArrayList<String>();
        for (var item : items.stream().filter(i -> !i.isRemoved()).toList()) {
            var draft = draftLogic.latestOfItem(user.companyId(), bidId, item.getId());
            draft.ifPresent(d -> picked.add(new PickedDraft(path(item), approved(item, d))));
            var hasFile = files.stream().anyMatch(f -> item.getId().equals(f.dossierItemId()));
            if (item.isRequired() && draft.isEmpty() && !hasFile) {
                missing.add(item.getName());
            }
        }
        if (!missing.isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, "item_missing",
                    "Còn mục bắt buộc chưa có nội dung: " + String.join(", ", missing) + ".");
        }
        return Optional.of(picked);
    }

    private static Draft approved(DossierItem item, Draft draft) {
        if (draft.getReview() != DraftReview.APPROVED) {
            throw new ApiException(HttpStatus.CONFLICT, "draft_not_approved",
                    "Mục " + item.getName() + " chưa được duyệt.");
        }
        return draft;
    }

    private static String path(DossierItem item) {
        return "ban-nhap/muc-%02d.txt".formatted(item.getPosition());
    }
}
