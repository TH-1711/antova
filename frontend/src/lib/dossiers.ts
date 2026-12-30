// Bảng hồ sơ: API chấm chưa có nên kết quả chấm và giai đoạn là dữ liệu mẫu.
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

/** ">=" hoặc "≥", số kiểu Việt Nam, rồi đơn vị. */
const THRESHOLD = /^(?:>=|≥)\s*(\d{1,3}(?:\.\d{3})+|\d+)(?:,(\d+))?(\s*)([^\d\s.,].*)$/;

/** Toán tử hoặc một số khác trong phần đơn vị, tức điều kiện ghép nhiều ngưỡng. Số dính chữ như "m2" là đơn vị. */
const EXTRA_THRESHOLD = /[<>≤≥=]|(?<![\p{L}\d])\d/u;

/** Ngưỡng của điều kiện và cách viết một số cùng đơn vị. null khi không đọc được. */
function readThreshold(condition: string) {
  const match = THRESHOLD.exec(condition.trim());
  if (!match) return null;
  const [, whole = '', decimals = '', space = '', unit = ''] = match;
  const value = Number(`${whole.replaceAll('.', '')}.${decimals || '0'}`);
  if (!Number.isFinite(value) || value <= 0 || EXTRA_THRESHOLD.test(unit)) return null;
  const format = new Intl.NumberFormat('vi-VN', { maximumFractionDigits: Math.min(decimals.length, 20) });
  return { value, write: (n: number) => `${format.format(n)}${space}${unit}` };
}

const missingDocFor = (name: string) =>
  name.normalize('NFC').toLowerCase().includes('hợp đồng') ? 'bien_ban_nghiem_thu' : 'giay_to_chung_minh';

/** Kết quả mẫu, xoay vòng theo vị trí và không mâu thuẫn với điều kiện. */
export function mockResult(requirement: Requirement, index: number): CheckResult {
  const base = { requirement_id: requirement.id, page: requirement.page, missing_docs: [], company_value: null };
  const threshold = readThreshold(requirement.condition);
  if (!threshold) return { ...base, status: 'chua_ro', reason: 'Chưa đọc được ngưỡng của điều kiện này' };

  const { value, write } = threshold;
  if (index % 3 === 1) {
    const short = Math.floor((value * 4) / 5);
    const reason = `Thiếu ${write(value - short)} so với yêu cầu`;
    return { ...base, status: 'khong_dat', company_value: write(short), reason };
  }
  if (index % 3 === 2) return { ...base, status: 'dat', company_value: write(value), reason: 'Đáp ứng yêu cầu' };
  return {
    ...base,
    status: 'chua_ro',
    reason: 'Chưa có giấy tờ chứng minh cho yêu cầu này',
    missing_docs: [missingDocFor(requirement.name)],
  };
}

export function buildRows(requirements: Requirement[]): CheckRow[] {
  return requirements.map((requirement, index) => ({
    requirement,
    result: requirement.confirmed ? mockResult(requirement, index) : null,
  }));
}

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
