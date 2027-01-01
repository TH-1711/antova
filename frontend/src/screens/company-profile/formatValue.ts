import { formatMoney } from '@/lib/format';

const count = new Intl.NumberFormat('vi-VN');

/** Giá trị một chỉ số kèm đơn vị. */
export function formatValue(value: number | null, unit: string | null) {
  if (value === null) return 'Chưa nhập';
  if (unit === 'VND') return formatMoney(value);
  return `${count.format(value)} ${unit ?? ''}`.trim();
}
