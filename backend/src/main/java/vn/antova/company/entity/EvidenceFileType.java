package vn.antova.company.entity;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Loại file được nhận làm minh chứng: đuôi tên phải khớp các byte đầu. */
public enum EvidenceFileType {
    PDF("application/pdf", new byte[] {'%', 'P', 'D', 'F', '-'}, "pdf"),
    JPEG("image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}, "jpg", "jpeg"),
    PNG("image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}, "png");

    private final String contentType;
    private final byte[] head;
    private final List<String> extensions;

    EvidenceFileType(String contentType, byte[] head, String... extensions) {
        this.contentType = contentType;
        this.head = head;
        this.extensions = List.of(extensions);
    }

    public String contentType() {
        return contentType;
    }

    /** Rỗng khi đuôi tên lạ hoặc nội dung không đúng loại mà đuôi tên nói. */
    public static Optional<EvidenceFileType> match(String fileName, byte[] content) {
        var dot = fileName.lastIndexOf('.');
        var extension = dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(type -> type.extensions.contains(extension) && type.startsWithHead(content))
                .findFirst();
    }

    private boolean startsWithHead(byte[] content) {
        return content.length >= head.length && Arrays.equals(content, 0, head.length, head, 0, head.length);
    }
}
