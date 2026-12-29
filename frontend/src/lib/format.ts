const money = new Intl.NumberFormat('vi-VN', { style: 'currency', currency: 'VND' });
const dateTime = new Intl.DateTimeFormat('vi-VN', {
  dateStyle: 'short',
  timeStyle: 'short',
  timeZone: 'Asia/Ho_Chi_Minh',
});
const DAY = 86_400_000;

export const formatMoney = (value: number) => money.format(value);
export const formatDateTime = (iso: string) => dateTime.format(new Date(iso));

export function daysLeft(iso: string, now = Date.now()) {
  const days = Math.ceil((new Date(iso).getTime() - now) / DAY);
  return days > 0 ? `Còn ${days} ngày` : 'Đã đóng';
}
