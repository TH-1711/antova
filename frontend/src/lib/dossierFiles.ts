// File hồ sơ đọc tại máy, chưa gửi lên máy chủ. Không import gì, để Node nạp thẳng khi test.
export type DossierFile = { name: string; text: string };

/** Thêm một file. Trùng tên thì thay tại chỗ. File không dùng được thì giữ nguyên danh sách và báo lý do. */
export function addDossierFile(list: readonly DossierFile[], file: DossierFile) {
  const reject = (error: string) => ({ files: [...list], error });
  if (!file.name.toLowerCase().endsWith('.txt')) return reject(`${file.name} không phải file chữ (.txt).`);
  if (!file.text.trim()) return reject(`${file.name} không có chữ nào. Chọn file khác.`);

  const known = list.some((f) => f.name === file.name);
  const files = known ? list.map((f) => (f.name === file.name ? file : f)) : [...list, file];
  return { files, error: '' };
}

export const removeDossierFile = (list: readonly DossierFile[], name: string) =>
  list.filter((f) => f.name !== name);

/** Số trang có chữ, các trang ngăn nhau bằng \f. */
export const countPages = (text: string) => text.split('\f').filter((page) => page.trim()).length;
