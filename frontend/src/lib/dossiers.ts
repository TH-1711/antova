// Bảng hồ sơ: kiểu của kết quả chấm và kết luận. Giai đoạn vẫn là dữ liệu mẫu.
// Chỉ import type, để Node nạp thẳng file này khi test.
import type { Requirement } from './api';
import type { Severity } from './scores';

export type CheckStatus = 'dat' | 'khong_dat' | 'chua_ro';
export type Conclusion = 'chua_nop_duoc' | 'can_bo_sung' | 'san_sang_duyet' | 'cho_xac_nhan';
export type CheckResult = {
  requirement_id: string;
  status: CheckStatus;
  reason: string;
  page: number;
  missing_docs: string[];
  company_value: string | null;
  severity: Severity | null;
};
/** result là null khi người dùng chưa xác nhận yêu cầu. */
export type CheckRow = { requirement: Requirement; result: CheckResult | null };

export const STAGES: readonly string[] = [
  'Mới phát hiện',
  'Đang đánh giá',
  'Lập kế hoạch',
  'Đang soạn',
  'Đang kiểm',
  'Chờ duyệt',
  'Đã khóa',
];
/** Giai đoạn mẫu, đếm từ 1. */
export const MOCK_STAGE = 2;

/** Kết luận cả hồ sơ, theo mục 5.3 tài liệu kỹ thuật. Xét từ trên xuống. */
export function conclude(rows: CheckRow[]): Conclusion {
  const fatalFailed = rows.some(
    ({ requirement, result }) => requirement.severity === 'Gây loại' && result !== null && result.status !== 'dat',
  );
  if (fatalFailed) return 'chua_nop_duoc';
  if (rows.some((row) => row.result === null)) return 'cho_xac_nhan';
  if (rows.some((row) => row.result?.status !== 'dat')) return 'can_bo_sung';
  return 'san_sang_duyet';
}
