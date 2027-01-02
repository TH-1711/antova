import { ApiError, request, requestBlob, requestData } from '@/lib/api';
import type { DossierStage } from '@/lib/dossiers';
import type { Score } from '@/lib/scores';

export type BidFile = { id: string; fileName: string; contentType: string; sizeBytes: number; uploadedAt: string };

const bidPath = (bidId: string) => `/bids/${encodeURIComponent(bidId)}`;
const filePath = (bidId: string, fileId: string) => `${bidPath(bidId)}/files/${encodeURIComponent(fileId)}`;

/** stale: yêu cầu đã được trích lại sau lúc chấm. */
export type SavedScore = Score & { scoredAt: string; stale: boolean };

/** Giai đoạn và file của một hồ sơ. Hồ sơ là một gói đang dự thầu. */
export const dossiersApi = {
  priceViewers: (bidId: string, signal: AbortSignal) =>
    requestData<string[]>(`/bids/${encodeURIComponent(bidId)}/price-viewers`, { signal }),
  choosePriceViewers: (bidId: string, userIds: string[]) =>
    requestData<string[]>(`/bids/${encodeURIComponent(bidId)}/price-viewers`, { method: 'PUT', body: { userIds } }),
  stage: (bidId: string, signal: AbortSignal) =>
    requestData<{ stage: DossierStage }>(`${bidPath(bidId)}/stage`, { signal }).then((r) => r.stage),
  files: (bidId: string, signal: AbortSignal) => requestData<BidFile[]>(`${bidPath(bidId)}/files`, { signal }),
  upload: (bidId: string, file: File) => {
    const body = new FormData();
    body.append('file', file);
    return requestData<BidFile>(`${bidPath(bidId)}/files`, { method: 'POST', body });
  },
  removeFile: (bidId: string, fileId: string) => request<void>(filePath(bidId, fileId), { method: 'DELETE' }),
  content: (bidId: string, fileId: string) => requestBlob(`${filePath(bidId, fileId)}/content`),
  /** Kết quả chấm đã lưu, null khi hồ sơ chưa được chấm. */
  savedScore: (bidId: string, signal: AbortSignal) =>
    requestData<SavedScore>(`${bidPath(bidId)}/score`, { signal }).catch((e: unknown) => {
      if (e instanceof ApiError && e.code === 'not_found') return null;
      throw e;
    }),
};

/** Cỡ file cho người đọc, ví dụ "12 KB", "1,5 MB". */
export function formatSize(bytes: number) {
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / 1024 / 1024).toLocaleString('vi-VN', { maximumFractionDigits: 1 })} MB`;
}
