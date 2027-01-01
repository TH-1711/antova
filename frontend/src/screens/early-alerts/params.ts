// Đọc giá trị đến từ ngoài (URL, dữ liệu nguồn). Không import gì để node --test nạp thẳng được.

const MAX_PAGE = 100_000;

/** Trang trên URL. Không phải số nguyên 1..100000 thì về trang 1. */
export function pageFrom(value: string | null): number {
  if (!value || !/^\d+$/.test(value)) return 1;
  const page = Number(value);
  return page >= 1 && page <= MAX_PAGE ? page : 1;
}

/** Chỉ nhận URL tuyệt đối http(s), trả nguyên chuỗi gốc. Còn lại là null để không đặt vào href. */
export function sourceLinkOf(url: string | null): string | null {
  // Bắt buộc có "//" và tên máy: "http:abc" đặt vào href sẽ thành đường dẫn tương đối.
  if (!url || !/^https?:\/\/[^/\\]/i.test(url)) return null;
  try {
    // Không dùng URL.canParse: Safari dưới 17 chưa có, gọi vào là hỏng cả trang.
    new URL(url);
    return url;
  } catch {
    return null;
  }
}
