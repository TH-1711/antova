const escapeRegExp = (s: string) => s.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');

/** Câu trích mở đầu hay kết thúc bằng chữ số thì không được khớp giữa một số dài hơn, như 150 trong 1.150. */
function quotePattern(words: string[]) {
  const body = words.map(escapeRegExp).join('\\s+');
  const head = /^\d/.test(words[0] ?? '') ? '(?<!\\d[.,]?)' : '';
  const tail = /\d$/.test(words[words.length - 1] ?? '') ? '(?![.,]?\\d)' : '';
  return new RegExp(head + body + tail);
}

/**
 * Tách trang quanh câu trích. Khớp bỏ qua khác biệt khoảng trắng, xuống dòng và dạng Unicode (NFC).
 * Không thấy thì match rỗng và before là cả trang.
 */
export function splitByQuote(text: string, quote: string) {
  const page = text.normalize('NFC');
  const words = quote.normalize('NFC').split(/\s+/).filter(Boolean);
  const found = words.length > 0 ? quotePattern(words).exec(page) : null;
  if (!found) return { before: page, match: '', after: '' };
  const end = found.index + found[0].length;
  return { before: page.slice(0, found.index), match: found[0], after: page.slice(end) };
}
