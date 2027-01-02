const MAX_BYTES = 5 * 1024 * 1024;

/** Lý do không nhận một file chữ, chuỗi rỗng là nhận. Đọc vài byte đầu để bắt PDF đổi đuôi. */
export async function rejectReason(file: File): Promise<string> {
  if (!/\.txt$/i.test(file.name) && file.type !== 'text/plain') return `${file.name}: chỉ nhận file chữ .txt.`;
  if (file.size > MAX_BYTES) return `${file.name}: file lớn hơn 5 MB.`;
  const head = await file.slice(0, 1024).text();
  const binary = head.startsWith('%PDF') || head.includes('\u0000');
  return binary ? `${file.name}: đây không phải file chữ, có thể là PDF đổi đuôi.` : '';
}
