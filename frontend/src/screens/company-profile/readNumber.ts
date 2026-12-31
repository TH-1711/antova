import { ApiError } from '@/lib/api';

/**
 * Đọc số nguyên không âm từ ô nhập, trống thì null. Giới hạn 15 chữ số vì số lớn hơn bị làm tròn
 * trong trình duyệt. Số tiền cho gõ dấu chấm (1.200.000); số đếm thì không, để 1.5 không thành 15.
 */
export function readNumber(raw: string, field: string, money: boolean): number | null {
  const digits = raw.replace(money ? /[.\s]/g : /\s/g, '');
  if (!digits) return null;
  if (!/^\d{1,15}$/.test(digits)) {
    const message = 'Nhập số nguyên, tối đa 15 chữ số.';
    throw new ApiError('validation_error', 'Thông tin nhập chưa hợp lệ.', { [field]: message });
  }
  return Number(digits);
}
