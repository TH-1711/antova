package vn.antova.aihub.service;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.antova.aihub.dto.DossierItemRequest;
import vn.antova.aihub.dto.DossierItemResponse;
import vn.antova.aihub.entity.DossierItem;
import vn.antova.aihub.entity.DossierItemKind;
import vn.antova.aihub.entity.DraftKind;
import vn.antova.aihub.logic.DossierItemLogic;
import vn.antova.common.security.CurrentUser;
import vn.antova.common.web.ApiException;
import vn.antova.forecast.service.BidFileService;
import vn.antova.forecast.service.BidService;
import vn.antova.forecast.service.DossierLockService;

/** Danh mục hồ sơ của một gói. */
@Service
@Transactional
public class DossierItemService {

    private final DossierItemLogic itemLogic;
    private final BidService bidService;
    private final BidFileService fileService;
    private final DossierLockService lockService;

    public DossierItemService(DossierItemLogic itemLogic, BidService bidService, BidFileService fileService,
            DossierLockService lockService) {
        this.itemLogic = itemLogic;
        this.bidService = bidService;
        this.fileService = fileService;
        this.lockService = lockService;
    }

    @Transactional(readOnly = true)
    public List<DossierItemResponse> list(CurrentUser user, UUID bidId) {
        bidService.get(user, bidId);
        var files = fileService.list(user, bidId);
        return itemLogic.list(user.companyId(), bidId).stream()
                .map(item -> toResponse(item, files.stream()
                        .filter(f -> item.getId().equals(f.dossierItemId()))
                        .map(f -> new DossierItemResponse.File(f.id(), f.fileName()))
                        .toList()))
                .toList();
    }

    /** Gói đã có danh mục thì giữ nguyên. */
    public void createFrame(CurrentUser user, UUID bidId, Set<String> departmentsWithRequirements) {
        if (itemLogic.list(user.companyId(), bidId).isEmpty()) {
            itemLogic.createFrame(user.companyId(), bidId, departmentsWithRequirements);
        }
    }

    public List<DossierItemResponse> add(CurrentUser user, UUID bidId, DossierItemRequest request) {
        lockService.requireUnlocked(user, bidId);
        var kind = DossierItemKind.valueOf(request.kind() == null ? "MIXED" : request.kind());
        var item = itemLogic.add(user.companyId(), bidId, request.name().strip(), kind);
        var draftKind = kind == DossierItemKind.TEXT || kind == DossierItemKind.MIXED ? DraftKind.CAPABILITY : null;
        item.assign(draftKind, request.departmentCode(), request.required());
        return list(user, bidId);
    }

    public List<DossierItemResponse> update(CurrentUser user, UUID bidId, UUID id, DossierItemRequest request) {
        lockService.requireUnlocked(user, bidId);
        var item = itemLogic.get(user.companyId(), bidId, id);
        item.rename(request.name().strip());
        item.assign(item.getDraftKind(), request.departmentCode(), request.required());
        item.remove(null);
        return list(user, bidId);
    }

    public void remove(CurrentUser user, UUID bidId, UUID id, String reason) {
        lockService.requireUnlocked(user, bidId);
        var item = itemLogic.get(user.companyId(), bidId, id);
        var given = reason == null ? "" : reason.strip();
        if (item.isRequired() && given.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "reason_required", "Bỏ mục bắt buộc phải ghi lý do.");
        }
        item.remove(given.isEmpty() ? "Không cần cho gói này" : given.substring(0, Math.min(given.length(), 500)));
    }

    /** Tải file có sẵn vào mục: mục đủ mà không cần agent. */
    public List<DossierItemResponse> attach(CurrentUser user, UUID bidId, UUID id, String name, byte[] content) {
        lockService.requireUnlocked(user, bidId);
        var item = itemLogic.get(user.companyId(), bidId, id);
        var file = item.getKind() == DossierItemKind.PRICE
                ? fileService.uploadPrice(user, bidId, name, content)
                : fileService.upload(user, bidId, name, content);
        fileService.place(user, bidId, file.id(), item.getId());
        return list(user, bidId);
    }

    private static DossierItemResponse toResponse(DossierItem item, List<DossierItemResponse.File> files) {
        return new DossierItemResponse(item.getId(), item.getPosition(), item.getName(), item.getKind().name(),
                item.getDraftKind() == null ? null : item.getDraftKind().name(), item.getDepartmentCode(),
                item.isRequired(), item.getRemovedReason(), files);
    }
}
