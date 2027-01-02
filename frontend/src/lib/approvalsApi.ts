// Cổng duyệt, khóa hồ sơ và tải bộ hồ sơ.
import { requestBlob, requestData } from '@/lib/api';

export type Approval = {
  id: string;
  bidId: string;
  gate: 2 | 3 | 4;
  /** Chỉ cổng 3 có. */
  draftId: string | null;
  approvedBy: string;
  approvedAt: string;
  /** Máy chủ tính: false khi lượt duyệt không còn khớp với hồ sơ hiện tại. */
  valid: boolean;
};

export type DossierLock = {
  id: string;
  bidId: string;
  version: number;
  lockedBy: string;
  lockedAt: string;
  manifest: string;
  /** Ba trường mở khóa là null khi đang khóa. */
  unlockedBy: string | null;
  unlockedAt: string | null;
  unlockReason: string | null;
};

export type Seal = { lock: DossierLock; warnings: string[] };

const bidPath = (bidId: string) => `/bids/${encodeURIComponent(bidId)}`;

export const approvalsApi = {
  /** Mới nhất ở trên. */
  list: (bidId: string, signal: AbortSignal) =>
    requestData<Approval[]>(`/approvals?bidId=${encodeURIComponent(bidId)}`, { signal }),
  /** Cổng 3 không đi đường này: duyệt bản nháp thì máy chủ tự ghi. */
  approve: (bidId: string, gate: 2 | 4) =>
    requestData<Approval>('/approvals', { method: 'POST', body: { bidId, gate } }),
  locks: (bidId: string, signal: AbortSignal) =>
    requestData<DossierLock[]>(`${bidPath(bidId)}/locks`, { signal }),
  lock: (bidId: string) => requestData<Seal>(`${bidPath(bidId)}/locks`, { method: 'POST' }),
  unlock: (bidId: string, lockId: string, reason: string) =>
    requestData<DossierLock>(`${bidPath(bidId)}/locks/${encodeURIComponent(lockId)}`, {
      method: 'PATCH',
      body: { reason },
    }),
  archive: (bidId: string) => requestBlob(`${bidPath(bidId)}/archive`),
};
