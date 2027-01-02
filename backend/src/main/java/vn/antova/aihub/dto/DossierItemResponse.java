package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;

public record DossierItemResponse(
        UUID id,
        int position,
        String name,
        String kind,
        String draftKind,
        String departmentCode,
        boolean required,
        String removedReason,
        List<File> files) {

    public record File(UUID id, String fileName) {}
}
