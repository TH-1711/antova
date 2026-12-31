const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
const dateTime = new Intl.DateTimeFormat('vi-VN', {
  dateStyle: 'short',
  timeStyle: 'short',
  timeZone: 'Asia/Ho_Chi_Minh',
});
const date = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeZone: 'Asia/Ho_Chi_Minh' });
const DAY = 86_400_000;

export const formatMoney = (value: number) => money.format(value);
const short = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 });
/** Số tiền rút gọn cho số to ở đầu trang: "12,8 tỷ". Chỗ cần chính xác thì dùng formatMoney. */
export function formatShortMoney(value: number) {
  // Từ 999.995.000 trở lên thì làm tròn theo triệu sẽ ra "1.000 triệu", nên tính là tỷ.
  if (value >= 999_995_000) return `${short.format(value / 1e9)} tỷ`;
  if (value >= 1e6) return `${short.format(value / 1e6)} triệu`;
  return formatMoney(value);
}
export const formatDateTime = (iso: string) => dateTime.format(new Date(iso));

/** Viết điều kiện cho dễ đọc: ">= 900.000.000 VND" thành "Tối thiểu 900.000.000 đồng". Chữ khác giữ nguyên. */
export const readableCondition = (condition: string) =>
  condition
    .replace(/^\s*(?:>=|≥)\s*/, 'Tối thiểu ')
    .replace(/^\s*(?:<=|≤)\s*/, 'Tối đa ')
    .replace(/\bVND\b/g, 'đồng');

const closing = new Intl.DateTimeFormat('vi-VN', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
  timeZone: 'Asia/Ho_Chi_Minh',
});
/** Giờ đóng thầu, đủ ngày tháng năm để không đọc nhầm. */
export const formatClosing = (iso: string) => closing.format(new Date(iso));

/** Nhận ngày không có giờ, dạng 2027-01-31. */
export const formatDate = (day: string) => date.format(new Date(day));

/** Ngày không có giờ đã qua chưa, tính theo giờ Việt Nam. Đúng ngày hết hạn thì vẫn còn hiệu lực. */
export const isPastDay = (day: string, now = Date.now()) =>
  new Date(`${day}T23:59:59+07:00`).getTime() < now;

export const daysUntil = (iso: string, now = Date.now()) => Math.ceil((new Date(iso).getTime() - now) / DAY);

export const isClosed = (iso: string, now = Date.now()) => daysUntil(iso, now) <= 0;

/** Câu nhắc hạn đóng thầu ở đầu trang. */
export function closingIn(iso: string, now = Date.now()) {
  const days = daysUntil(iso, now);
  return days > 0 ? `Đóng thầu sau ${days} ngày` : 'Đã đóng thầu';
}

export function daysLeft(iso: string, now = Date.now()) {
  const days = daysUntil(iso, now);
  return days > 0 ? `Còn ${days} ngày` : 'Đã đóng';
}
