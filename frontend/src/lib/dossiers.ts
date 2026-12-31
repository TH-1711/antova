// Bảng hồ sơ: kiểu của kết quả chấm. Giai đoạn của hồ sơ vẫn là dữ liệu mẫu.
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
  /** Chỉ kết quả của API chấm mới có. */
  severity?: Severity | null;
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
