import { ApiError } from '@/lib/api';
import type { TasteProfile } from '@/lib/matching';

/** Nhận số viết có dấu chấm, phẩy hay khoảng trắng. Ô trống là null. */
function price(form: FormData, name: string) {
  const digits = String(form.get(name)).replace(/[\s.,]/g, '');
  if (!digits) return null;
  if (!/^\d{1,15}$/.test(digits)) {
    throw new ApiError('validation', 'Khoảng giá chưa hợp lệ.', { [name]: 'Chỉ nhập số tiền, ví dụ 1.000.000.000.' });
  }
  return Number(digits);
}

export const toProfile = (form: FormData): TasteProfile => ({
  categories: form.getAll('categories').map(String),
  provinces: form.getAll('provinces').map(String),
  minPrice: price(form, 'minPrice'),
  maxPrice: price(form, 'maxPrice'),
});
