import {
  canDownload,
  gateState,
  lockBlockers,
  lockState,
  packageFingerprint,
  planFingerprint,
  type Approvals,
} from '@/lib/approvalRules';
import type { Draft } from '@/lib/aiHub';
import type { BidFile, SavedScore } from '@/lib/dossiersApi';

/** Mã các yêu cầu chưa đạt, null khi hồ sơ chưa được chấm hoặc điểm đã cũ. */
export const unmetOf = (score: SavedScore | null) =>
  score && !score.stale ? score.results.filter((r) => r.status !== 'dat').map((r) => r.requirement_id) : null;

export const planGate = (approvals: Approvals, score: SavedScore | null) =>
  gateState(approvals[2], planFingerprint(unmetOf(score)));

type Dossier = {
  drafts: readonly Draft[];
  files: readonly BidFile[];
  score: SavedScore | null;
  approvals: Approvals;
  dossierLocked: boolean;
};

/** Trạng thái cổng 4, tính lại mỗi khi dữ liệu đổi. */
export function lockGate({ drafts, files, score, approvals, dossierLocked }: Dossier) {
  const blockers = lockBlockers(planGate(approvals, score), drafts);
  const fingerprint = packageFingerprint(drafts, files);
  const lock = lockState(approvals[4], fingerprint, blockers);
  return {
    blockers,
    fingerprint,
    lock,
    /** Đã khóa nhưng tài liệu không còn giống lúc khóa. */
    changed: approvals[4] !== undefined && approvals[4].fingerprint !== fingerprint,
    download: canDownload(lock, dossierLocked),
  };
}
