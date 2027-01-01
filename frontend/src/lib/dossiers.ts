// Bảng hồ sơ: kiểu của kết quả chấm và bảy giai đoạn.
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

export type DossierStage =
  | 'DISCOVERED'
  | 'EVALUATING'
  | 'PLANNING'
  | 'DRAFTING'
  | 'CHECKING'
  | 'AWAITING_APPROVAL'
  | 'LOCKED';

/** Đúng thứ tự của enum DossierStage ở backend. unbuilt là giai đoạn chưa có chức năng để đạt tới. */
export const STAGES: readonly { id: DossierStage; label: string; unbuilt?: boolean }[] = [
  { id: 'DISCOVERED', label: 'Mới phát hiện' },
  { id: 'EVALUATING', label: 'Đang đánh giá' },
  // TODO: chưa có chức năng lập kế hoạch.
  { id: 'PLANNING', label: 'Lập kế hoạch', unbuilt: true },
  { id: 'DRAFTING', label: 'Đang soạn' },
  { id: 'CHECKING', label: 'Đang kiểm' },
  // TODO: chưa có chức năng trình duyệt.
  { id: 'AWAITING_APPROVAL', label: 'Chờ duyệt', unbuilt: true },
  { id: 'LOCKED', label: 'Đã khóa' },
];
