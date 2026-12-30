const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
const dateTime = new Intl.DateTimeFormat('vi-VN', {
  dateStyle: 'short',
  timeStyle: 'short',
  timeZone: 'Asia/Ho_Chi_Minh',
});
const date = new Intl.DateTimeFormat('vi-VN', { dateStyle: 'short', timeZone: 'Asia/Ho_Chi_Minh' });
const DAY = 86_400_000;

export const formatMoney = (value: number) => money.format(value);
export const formatDateTime = (iso: string) => dateTime.format(new Date(iso));

/** Nhận ngày không có giờ, dạng 2027-01-31. */
export const formatDate = (day: string) => date.format(new Date(day));

/** Ngày không có giờ đã qua chưa, tính theo giờ Việt Nam. Đúng ngày hết hạn thì vẫn còn hiệu lực. */
export const isPastDay = (day: string, now = Date.now()) =>
  new Date(`${day}T23:59:59+07:00`).getTime() < now;

export function daysLeft(iso: string, now = Date.now()) {
  const days = Math.ceil((new Date(iso).getTime() - now) / DAY);
  return days > 0 ? `Còn ${days} ngày` : 'Đã đóng';
}
