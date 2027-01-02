// Luật hiển thị của các cổng duyệt. Máy chủ quyết định lượt duyệt còn hiệu lực hay không (valid).
// Chỉ import type, để Node nạp thẳng file này khi test.
import type { Draft, DraftKind } from './aiHub';
import type { Approval, approvalsApi, DossierLock, Seal } from './approvalsApi';

export type GateState = 'WAITING' | 'APPROVED' | 'STALE';
export type Section = { kind: DraftKind; title: string };

const REQUIRED: readonly Section[] = [
  { kind: 'COVER_LETTER', title: 'Đơn dự thầu' },
  { kind: 'CAPABILITY', title: 'Năng lực và kinh nghiệm' },
  { kind: 'TECHNICAL', title: 'Đề xuất kỹ thuật' },
];
const PERSONNEL: Section = { kind: 'PERSONNEL', title: 'Nhân sự chủ chốt' };

/** Danh sách bản nháp xếp mới nhất trước. Lần soạn lại đang chạy hoặc lỗi không thay bản xong gần nhất. */
export const latestReady = (drafts: readonly Draft[], kind: DraftKind) =>
  drafts.find((d) => d.kind === kind && d.status === 'DONE');

/** Các mục của bộ hồ sơ. Mục không bắt buộc chỉ có khi đã soạn xong. */
export const sectionsFor = (drafts: readonly Draft[]): Section[] =>
  latestReady(drafts, PERSONNEL.kind) ? [...REQUIRED, PERSONNEL] : [...REQUIRED];

/** Cổng 2 và 4 duyệt cả hồ sơ. */
export function gateState(approvals: readonly Approval[], gate: 2 | 4): GateState {
  const mine = approvals.filter((a) => a.gate === gate);
  if (mine.length === 0) return 'WAITING';
  return mine.some((a) => a.valid) ? 'APPROVED' : 'STALE';
}

/** Cổng 3: bản nháp đã duyệt còn phải có lượt duyệt còn hiệu lực. */
export function draftState(draft: Draft, approvals: readonly Approval[]) {
  if (draft.review !== 'APPROVED') return draft.review;
  const live = approvals.some((a) => a.gate === 3 && a.draftId === draft.id && a.valid);
  return live ? 'APPROVED' : 'STALE';
}

const PLAN_BLOCKERS: Record<GateState, string[]> = {
  WAITING: ['Cổng 2 chưa được duyệt.'],
  STALE: ['Cổng 2 đã hết hiệu lực, cần duyệt lại.'],
  APPROVED: [],
};
const DRAFT_BLOCKERS = {
  WAITING: 'bản nháp đang chờ duyệt',
  REJECTED: 'bản nháp cần sửa',
  STALE: 'lượt duyệt đã hết hiệu lực',
  APPROVED: null,
} as const;

/** Lý do chưa khóa được. Rỗng là khóa được. */
export function lockBlockers(drafts: readonly Draft[], approvals: readonly Approval[]): string[] {
  const sections = sectionsFor(drafts).flatMap(({ kind, title }) => {
    const draft = latestReady(drafts, kind);
    const reason = draft ? DRAFT_BLOCKERS[draftState(draft, approvals)] : 'chưa có bản nháp';
    return reason ? [`${title}: ${reason}.`] : [];
  });
  const running = drafts.some((d) => d.status === 'PENDING') ? ['AI đang soạn một mục. Chờ xong rồi khóa.'] : [];
  return [...PLAN_BLOCKERS[gateState(approvals, 2)], ...sections, ...running];
}

/** Lần khóa đang có hiệu lực. */
export const openLock = (locks: readonly DossierLock[]) => locks.find((l) => l.unlockedAt === null);

/** Duyệt cổng 4 rồi khóa. Cổng 4 còn hiệu lực thì chỉ khóa. */
export async function sealDossier(
  api: Pick<typeof approvalsApi, 'approve' | 'lock'>,
  bidId: string,
  gate4: GateState,
): Promise<Seal> {
  if (gate4 !== 'APPROVED') await api.approve(bidId, 4);
  return api.lock(bidId);
}

/** Tên file tải về, bỏ ký tự cấm của Windows và ký tự điều khiển. */
export function archiveName(tenderCode: string, version: number) {
  const code = tenderCode.replace(/[\\/<>:"|?*\p{Cc}]/gu, '');
  return `ho-so-${code || 'goi-thau'}-v${version}.zip`;
}
