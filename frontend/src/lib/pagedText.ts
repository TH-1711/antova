const PAGE_BREAK = '\f';
const MARKER = /^=+[ \t]*trang[ \t]+(\d{1,4})[ \t]*=+[ \t]*$/gim;

/**
 * Đổi HSMT thành chữ có ký tự ngắt trang, dạng mà backend tách trang.
 * File do pdftotext xuất đã có sẵn ký tự này. Chữ dán tay thì đánh dấu bằng dòng "=== Trang 5 ===".
 * Trang bị bỏ qua thành trang trắng để số trang vẫn đúng.
 */
export function toPagedText(text: string): string {
  if (text.includes(PAGE_BREAK)) return text;
  const [before = '', ...parts] = text.split(MARKER);
  if (parts.length === 0) return text;
  const pages: string[] = [before];
  for (let i = 0; i < parts.length; i += 2) {
    const index = Math.max(1, Number(parts[i])) - 1;
    pages[index] = `${pages[index] ?? ''}${parts[i + 1]}`;
  }
  return Array.from(pages, (page) => page ?? '').join(PAGE_BREAK);
}
