package vn.antova.common.text;

/** Làm sạch chữ người dùng nhập và chữ AI trích trước khi lưu hoặc so sánh. */
public final class Texts {

    private Texts() {}

    /** Bỏ ký tự NUL, đưa xuống dòng về LF và cắt khoảng trắng Unicode ở hai đầu, kể cả khoảng trắng không ngắt. */
    public static String clean(String value) {
        var text = value.replace("\0", "").replace("\r\n", "\n").replace('\r', '\n');
        int start = 0;
        int end = text.length();
        while (start < end && isBlank(text.charAt(start))) {
            start++;
        }
        while (end > start && isBlank(text.charAt(end - 1))) {
            end--;
        }
        return text.substring(start, end);
    }

    /** strip() bỏ sót U+00A0; U+200B và U+FEFF thì không nhìn thấy được. */
    private static boolean isBlank(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c) || c == '\u200B' || c == '\uFEFF';
    }
}
