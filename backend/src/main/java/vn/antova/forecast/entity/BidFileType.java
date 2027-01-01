package vn.antova.forecast.entity;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Loại file được nhận vào hồ sơ: đuôi tên phải khớp nội dung. */
public enum BidFileType {
    PDF("application/pdf", new byte[] {'%', 'P', 'D', 'F', '-'}, "pdf"),
    JPEG("image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}, "jpg", "jpeg"),
    PNG("image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}, "png"),
    /** File chữ không có byte đầu cố định, nên kiểm bằng cách giải mã. */
    TEXT("text/plain", new byte[0], "txt");

    private final String contentType;
    private final byte[] head;
    private final List<String> extensions;

    BidFileType(String contentType, byte[] head, String... extensions) {
        this.contentType = contentType;
        this.head = head;
        this.extensions = List.of(extensions);
    }

    public String contentType() {
        return contentType;
    }

    /** Rỗng khi đuôi tên lạ hoặc nội dung không đúng loại mà đuôi tên nói. */
    public static Optional<BidFileType> match(String fileName, byte[] content) {
        var dot = fileName.lastIndexOf('.');
        var extension = dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(type -> type.extensions.contains(extension) && type.accepts(content))
                .findFirst();
    }

    private boolean accepts(byte[] content) {
        if (this == TEXT) {
            return isUtf8Text(content);
        }
        return content.length >= head.length && Arrays.equals(content, 0, head.length, head, 0, head.length);
    }

    private static boolean isUtf8Text(byte[] content) {
        try {
            var text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
            return text.indexOf('\0') < 0 && !text.isBlank();
        } catch (CharacterCodingException e) {
            return false;
        }
    }
}
