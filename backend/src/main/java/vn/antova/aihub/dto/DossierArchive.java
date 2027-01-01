package vn.antova.aihub.dto;

import java.util.List;
import java.util.UUID;

/** Những gì sẽ ghi vào zip. content là null với file đính kèm, file được đọc lúc ghi để không giữ hết trong bộ nhớ. */
public record DossierArchive(UUID bidId, String fileName, String manifest, List<Item> items) {

    public record Item(DossierManifest.Entry entry, byte[] content) {}
}
