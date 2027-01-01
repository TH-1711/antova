// Luật của ba cổng duyệt: khi nào một lượt duyệt còn hiệu lực, khi nào khóa và tải được.
// Chỉ import type, để Node nạp thẳng file này khi test.
import type { Draft, DraftKind } from './aiHub';
import type { BidFile } from './dossiersApi';

export type GateId = 2 | 4;
export type Approval = { gate: GateId; fingerprint: string; approvedAt: string };
export type Approvals = Partial<Record<GateId, Approval>>;
export type GateState = 'WAITING' | 'APPROVED' | 'STALE';

/** Các mục AI soạn, theo thứ tự trong bộ hồ sơ. */
export const DRAFT_SECTIONS: readonly { kind: DraftKind; title: string }[] = [
  { kind: 'COVER_LETTER', title: 'Đơn dự thầu' },
  { kind: 'CAPABILITY', title: 'Năng lực và kinh nghiệm' },
  { kind: 'TECHNICAL', title: 'Đề xuất kỹ thuật' },
];

/** Danh sách bản nháp xếp mới nhất trước. Lần soạn lại đang chạy hoặc lỗi không thay bản xong gần nhất. */
export const latestReady = (drafts: readonly Draft[], kind: DraftKind) =>
  drafts.find((d) => d.kind === kind && d.status === 'DONE');

export function gateState(approval: Approval | undefined, fingerprint: string): GateState {
  if (!approval) return 'WAITING';
  return approval.fingerprint === fingerprint ? 'APPROVED' : 'STALE';
}

/** Dấu của danh sách yêu cầu chưa đạt. null là chưa chấm, khác với không còn yêu cầu nào chưa đạt. */
export const planFingerprint = (unmetIds: readonly string[] | null) =>
  JSON.stringify(unmetIds && [...unmetIds].sort());

/** Dấu của cả bộ tài liệu: bản nháp hiện hành của từng mục và các file đính kèm. */
export function packageFingerprint(drafts: readonly Draft[], files: readonly BidFile[]) {
  const sections = DRAFT_SECTIONS.map(({ kind }) => {
    const draft = latestReady(drafts, kind);
    return draft ? [draft.id, draft.review] : null;
  });
  const attached = files.map((f) => JSON.stringify([f.id, f.sizeBytes, f.uploadedAt])).sort();
  return JSON.stringify([sections, attached]);
}

const PLAN_BLOCKERS: Record<GateState, string[]> = {
  WAITING: ['Cổng 2 chưa được duyệt.'],
  STALE: ['Cổng 2 đã hết hiệu lực, cần duyệt lại.'],
  APPROVED: [],
};
const REVIEW_BLOCKERS = {
  WAITING: 'bản nháp đang chờ duyệt',
  REJECTED: 'bản nháp cần sửa',
  APPROVED: null,
} as const;

/** Lý do chưa khóa được. Rỗng là khóa được. */
export function lockBlockers(gate2: GateState, drafts: readonly Draft[]): string[] {
  const sections = DRAFT_SECTIONS.flatMap(({ kind, title }) => {
    const draft = latestReady(drafts, kind);
    const reason = draft ? REVIEW_BLOCKERS[draft.review] : 'chưa có bản nháp';
    return reason ? [`${title}: ${reason}.`] : [];
  });
  return [...PLAN_BLOCKERS[gate2], ...sections];
}

export function lockState(
  approval: Approval | undefined,
  fingerprint: string,
  blockers: readonly string[],
): GateState {
  const state = gateState(approval, fingerprint);
  return state === 'APPROVED' && blockers.length > 0 ? 'STALE' : state;
}

/** Tải được khi lượt khóa còn hiệu lực, hoặc máy chủ đã khóa hồ sơ vì gói đã nộp. */
export const canDownload = (lock: GateState, dossierLocked: boolean) => dossierLocked || lock === 'APPROVED';
