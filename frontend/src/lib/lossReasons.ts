// Lý do trượt: nhãn, thứ tự chọn yêu cầu, và ca cũ đáng báo tới đâu ở gói đang xét.
// Chỉ import type, để Node nạp thẳng file này khi test.
import type { Requirement } from './api';
import type { CheckRow, CheckStatus } from './dossiers';
import type { LossCase, LossCause, LossMatch } from './risks';

/** hint nói gói sau hệ thống sẽ làm gì, để người ghi chọn đúng. */
export const CAUSES: readonly { value: LossCause; label: string; hint: string }[] = [
  {
    value: 'LACK_CAPACITY',
    label: 'Chưa đủ năng lực',
    hint: 'Gói sau sẽ báo ngay ở màn đánh giá, trước khi bạn quyết định dự thầu.',
  },
  {
    value: 'MISSING_DOCUMENT',
    label: 'Thiếu hoặc hết hạn giấy tờ',
    hint: 'Gói sau AI sẽ hỏi bạn giấy này trước khi soạn.',
  },
  {
    value: 'NOT_PROVEN',
    label: 'Có nhưng hồ sơ chưa chứng minh được',
    hint: 'Gói sau AI sẽ soạn theo cách né bạn ghi, rồi soát lại.',
  },
  { value: 'PRICE', label: 'Thua giá', hint: 'Chỉ để thống kê, không gửi cho AI soạn. Đừng ghi con số giá dự thầu.' },
  { value: 'UNKNOWN', label: 'Chưa rõ', hint: 'AI chỉ nhắc nhẹ khi soát bản nháp.' },
];

export const causeLabel = (cause: LossCause) => CAUSES.find((c) => c.value === cause)?.label ?? 'Chưa rõ';

/** Nhóm yêu cầu, đúng mã của bước trích. Chỉ dùng khi yêu cầu bị trượt không có trong danh sách đã trích. */
export const REQUIREMENT_GROUPS: readonly { value: string; label: string }[] = [
  { value: 'hop_le', label: 'Tư cách hợp lệ' },
  { value: 'bao_dam_du_thau', label: 'Bảo đảm dự thầu' },
  { value: 'giay_to', label: 'Giấy tờ' },
  { value: 'tai_chinh', label: 'Tài chính' },
  { value: 'kinh_nghiem', label: 'Kinh nghiệm' },
  { value: 'nhan_su', label: 'Nhân sự' },
  { value: 'ky_thuat', label: 'Kỹ thuật' },
  { value: 'tien_do', label: 'Tiến độ' },
  { value: 'bao_hanh', label: 'Bảo hành' },
];

const STATUS_LABELS: Record<CheckStatus, string> = { khong_dat: 'chấm chưa đạt', chua_ro: 'chấm chưa rõ', dat: 'chấm đạt' };
const STATUS_RANKS: Record<CheckStatus, number> = { khong_dat: 0, chua_ro: 1, dat: 2 };

export type LostChoice = { requirement: Requirement; status: CheckStatus | null; reason: string };

/** Yêu cầu dễ là lý do trượt nhất đứng đầu: chấm chưa đạt, chưa rõ, chưa chấm, rồi đạt. */
export function lostChoices(
  requirements: readonly Requirement[],
  results: readonly { requirement_id: string; status: CheckStatus; reason: string }[],
): LostChoice[] {
  const byId = new Map(results.map((r) => [r.requirement_id, r]));
  const rank = ({ status }: LostChoice) => (status ? STATUS_RANKS[status] : 1.5);
  return requirements
    .map((requirement) => {
      const result = byId.get(requirement.id);
      return { requirement, status: result?.status ?? null, reason: result?.reason ?? '' };
    })
    .sort((a, b) => rank(a) - rank(b));
}

/** Một gói có thể trượt vì nhiều yêu cầu, mỗi yêu cầu ghi một ca. */
export const isRecorded = ({ requirement: r }: LostChoice, cases: readonly LossCase[]) =>
  cases.some(({ requirement: c }) => c?.name === r.name && c.page === r.page && c.quote === r.quote);

export function choiceLabel({ requirement, status }: LostChoice) {
  const place = `trang ${requirement.page}`;
  return `${requirement.name} (${status ? `${STATUS_LABELS[status]}, ` : ''}${place})`;
}

export const TITLE_LENGTH = 200;

/** Tên ca ghép từ tên gói và yêu cầu. Tên gói thường rất dài nên cắt tên gói, giữ đủ yêu cầu khi còn chỗ. */
export function lossTitle(tenderName: string, subject: string) {
  const end = `: ${subject}`.slice(0, TITLE_LENGTH - 20);
  const room = TITLE_LENGTH - end.length;
  const start = tenderName.length > room ? `${tenderName.slice(0, room - 1).trimEnd()}…` : tenderName;
  return start + end;
}

/** REPEATING: đang lặp lại. ASK: thiếu dữ liệu để biết. REMIND: chỉ nhắc. */
export type MatchLevel = 'REPEATING' | 'ASK' | 'REMIND';
export type MatchRow = { match: LossMatch; row: CheckRow; level: MatchLevel };

/** Chỉ ca cùng chỉ số mới được báo mạnh: cùng nhóm thì mới là có thể liên quan. */
export function matchLevel(matchedBy: LossMatch['matchedBy'], status: CheckStatus | null): MatchLevel {
  if (matchedBy !== 'METRIC' || status === 'dat') return 'REMIND';
  return status === 'khong_dat' ? 'REPEATING' : 'ASK';
}

const LEVELS: readonly MatchLevel[] = ['REPEATING', 'ASK', 'REMIND'];

/** Mỗi ca cũ một dòng, gắn với yêu cầu đáng lo nhất trong các yêu cầu nó khớp. Đáng lo nhất đứng đầu. */
export function matchRows(matches: readonly LossMatch[], rows: readonly CheckRow[]): MatchRow[] {
  const byId = new Map(rows.map((r) => [r.requirement.id, r]));
  const worst = (match: LossMatch) =>
    match.requirementIds
      .flatMap((id) => byId.get(id) ?? [])
      .map((row) => ({ match, row, level: matchLevel(match.matchedBy, row.result?.status ?? null) }))
      .sort((a, b) => LEVELS.indexOf(a.level) - LEVELS.indexOf(b.level))[0];
  return matches
    .flatMap((match) => worst(match) ?? [])
    .sort((a, b) => LEVELS.indexOf(a.level) - LEVELS.indexOf(b.level));
}
