// Luật hiển thị của các cổng duyệt. Máy chủ quyết định lượt duyệt còn hiệu lực hay không (valid).
// Chỉ import type, để Node nạp thẳng file này khi test.
import type { Draft, DraftKind } from './aiHub';
import type { Approval, approvalsApi, DossierLock, Seal } from './approvalsApi';

export type GateState = 'WAITING' | 'APPROVED' | 'STALE';
import type { DossierItem } from './dossierItems';
export type Section = { kind: DraftKind; title: string; itemId?: string };

const REQUIRED: readonly Section[] = [
  { kind: 'COVER_LETTER', title: 'Đơn dự thầu' },
  { kind: 'CAPABILITY', title: 'Năng lực và kinh nghiệm' },
  { kind: 'TECHNICAL', title: 'Đề xuất kỹ thuật' },
];
const PERSONNEL: Section = { kind: 'PERSONNEL', title: 'Nhân sự chủ chốt' };

/** Danh sách bản nháp xếp mới nhất trước. Lần soạn lại đang chạy hoặc lỗi không thay bản xong gần nhất. */
export const latestReady = (drafts: readonly Draft[], kind: DraftKind) =>
  drafts.find((d) => d.kind === kind && d.status === 'DONE');

/** Bản xong gần nhất của một mục: theo mục hồ sơ nếu có, không thì theo loại. */
export const draftsOf = (drafts: readonly Draft[], section: Section) =>
  drafts.filter((d) => (section.itemId ? d.dossierItemId === section.itemId : d.kind === section.kind));

const readyOf = (drafts: readonly Draft[], section: Section) =>
  draftsOf(drafts, section).find((d) => d.status === 'DONE');

/** Mục có bản chữ của gói dùng danh mục. Chưa soạn gì thì chỉ hiện mục bắt buộc mà AI soạn được. */
function itemSections(drafts: readonly Draft[], items: readonly DossierItem[]): Section[] {
  return items.flatMap((item) => {
    if (item.removedReason !== null || !item.draftKind) return [];
    const section = { kind: item.draftKind, title: item.name, itemId: item.id };
    // Mục đã đủ bằng file thì không có bản nháp để duyệt.
    return readyOf(drafts, section) || (item.required && item.files.length === 0) ? [section] : [];
  });
}

/** Các mục của bộ hồ sơ. Mục không bắt buộc chỉ có khi đã soạn xong. */
export function sectionsFor(drafts: readonly Draft[], items: readonly DossierItem[] = []): Section[] {
  if (items.length > 0) return itemSections(drafts, items);
  return latestReady(drafts, PERSONNEL.kind) ? [...REQUIRED, PERSONNEL] : [...REQUIRED];
}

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
export function lockBlockers(
  drafts: readonly Draft[],
  approvals: readonly Approval[],
  items: readonly DossierItem[] = [],
): string[] {
  const hasFile = (id?: string) => items.some((i) => i.id === id && i.files.length > 0);
  const sections = sectionsFor(drafts, items).flatMap((section) => {
    const draft = readyOf(drafts, section);
    if (!draft && hasFile(section.itemId)) return [];
    const reason = draft ? DRAFT_BLOCKERS[draftState(draft, approvals)] : 'chưa có bản nháp';
    return reason ? [`${section.title}: ${reason}.`] : [];
  });
  const fileOnly = items
    .filter((i) => i.required && i.removedReason === null && !i.draftKind && i.files.length === 0)
    .map((i) => `${i.name}: chưa có file.`);
  const running = drafts.some((d) => d.status === 'PENDING') ? ['AI đang soạn một mục. Chờ xong rồi khóa.'] : [];
  return [...PLAN_BLOCKERS[gateState(approvals, 2)], ...sections, ...fileOnly, ...running];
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
