package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;

/**
 * Nội dung của một hồ sơ tại một thời điểm. Duyệt cổng 4 băm cả bản này, khóa hồ sơ lưu lại nó.
 * entries là những gì nằm trong file zip. Ba mã và planApprovalId (lần duyệt cổng 2) là căn cứ của lần duyệt.
 */
public record DossierManifest(
        String documentSha256, String requirementsSha256, String capabilitySha256, UUID planApprovalId,
        List<Entry> entries) {

    /** Bản nháp có draftId và approvalId, file đính kèm có fileId, kết quả chấm không có ID nào. */
    public record Entry(String path, String sha256, UUID draftId, UUID approvalId, UUID fileId) {}
}
