const DOCS: Record<string, string> = {
  bien_ban_nghiem_thu: 'Biên bản nghiệm thu',
  giay_to_chung_minh: 'Giấy tờ chứng minh',
  don_du_thau: 'Đơn dự thầu',
  bang_tien_do_cung_cap: 'Bảng tiến độ cung cấp hàng hóa',
  chuong_III: 'Chương III của HSMT',
};

/** Tên các giấy còn thiếu. Mã lạ thì hiện nguyên mã. */
export const docNames = (codes: string[]) => codes.map((code) => DOCS[code] ?? code).join(', ');
