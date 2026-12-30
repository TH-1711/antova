import type { CapabilityKind } from '@/lib/capabilities';

export type KindInfo = {
  value: CapabilityKind;
  label: string;
  nameLabel: string;
  detailHint: string;
  /** Có thì hiện ô số tiền với nhãn này. */
  amountLabel?: string;
  /** Có thì hiện ô ngày với nhãn này. */
  expiresLabel?: string;
};

export const KINDS: readonly [KindInfo, ...KindInfo[]] = [
  {
    value: 'PRODUCT',
    label: 'Hàng hóa',
    nameLabel: 'Tên hàng hóa',
    detailHint: 'Hãng, xuất xứ, thông số chính.',
    amountLabel: 'Đơn giá (VND)',
  },
  {
    value: 'PERSONNEL',
    label: 'Nhân sự',
    nameLabel: 'Họ tên và vị trí',
    detailHint: 'Bằng cấp, số năm kinh nghiệm, chứng chỉ.',
    expiresLabel: 'Chứng chỉ hết hạn',
  },
  {
    value: 'FINANCE',
    label: 'Tài chính',
    nameLabel: 'Chỉ tiêu và năm',
    detailHint: 'Ví dụ doanh thu 2026, theo báo cáo đã kiểm toán.',
    amountLabel: 'Giá trị (VND)',
  },
  {
    value: 'CONTRACT',
    label: 'Hợp đồng tương tự',
    nameLabel: 'Tên hợp đồng',
    detailHint: 'Chủ đầu tư, phạm vi, thời gian thực hiện.',
    amountLabel: 'Giá trị hợp đồng (VND)',
  },
  {
    value: 'DOCUMENT',
    label: 'Giấy tờ',
    nameLabel: 'Tên giấy tờ',
    detailHint: 'Số, nơi cấp, nơi đang lưu bản gốc.',
    expiresLabel: 'Ngày hết hạn',
  },
];
