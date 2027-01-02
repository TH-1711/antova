const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
const DAY_PARTS = { day: '2-digit', month: '2-digit', year: 'numeric', timeZone: 'Asia/Ho_Chi_Minh' } as const;
const dateTime = new Intl.DateTimeFormat('vi-VN', { ...DAY_PARTS, hour: '2-digit', minute: '2-digit' });
const date = new Intl.DateTimeFormat('vi-VN', DAY_PARTS);
const DAY = 86_400_000;

export const formatMoney = (value: number) => money.format(value);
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
export const isPastDay = (day: string, now = Date.now()) => new Date(`${day}T23:59:59+07:00`).getTime() < now;

export const daysUntil = (iso: string, now = Date.now()) => Math.ceil((new Date(iso).getTime() - now) / DAY);

/** Còn từ 3 ngày trở xuống là gấp, từ 10 ngày trở xuống là sắp đến hạn. */
export function urgencyOf(iso: string, now = Date.now()) {
  const days = daysUntil(iso, now);
  if (days <= 0) return 'closed';
  if (days <= 3) return 'urgent';
  return days <= 10 ? 'soon' : 'later';
}

const short = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: 2 });
/** Số tiền gọn cho thẻ số liệu: "2,4 tỷ", "680 triệu". */
export function formatShortMoney(value: number) {
  if (value >= 1_000_000_000) return `${short.format(value / 1_000_000_000)} tỷ`;
  if (value >= 1_000_000) return `${short.format(value / 1_000_000)} triệu`;
  return money.format(value);
}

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

/** Chữ thường không dấu, để tìm "thiet bi" vẫn ra "thiết bị". */
export const fold = (text: string) =>
  text
    .normalize('NFD')
    .replace(/\p{Diacritic}/gu, '')
    .replace(/đ/gi, 'd')
    .toLowerCase();
