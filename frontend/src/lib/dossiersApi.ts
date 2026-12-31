import { request, requestData } from '@/lib/api';
import type { DossierStage } from '@/lib/dossiers';

export type BidFile = { id: string; fileName: string; contentType: string; sizeBytes: number; uploadedAt: string };

const bidPath = (bidId: string) => `/bids/${encodeURIComponent(bidId)}`;

/** Giai đoạn và file của một hồ sơ. Hồ sơ là một gói đang dự thầu. */
export const dossiersApi = {
  stage: (bidId: string, signal: AbortSignal) =>
    requestData<{ stage: DossierStage }>(`${bidPath(bidId)}/stage`, { signal }).then((r) => r.stage),
  files: (bidId: string, signal: AbortSignal) => requestData<BidFile[]>(`${bidPath(bidId)}/files`, { signal }),
  upload: (bidId: string, file: File) => {
    const body = new FormData();
    body.append('file', file);
    return requestData<BidFile>(`${bidPath(bidId)}/files`, { method: 'POST', body });
  },
  removeFile: (bidId: string, fileId: string) =>
    request<void>(`${bidPath(bidId)}/files/${encodeURIComponent(fileId)}`, { method: 'DELETE' }),
};

/** Cỡ file cho người đọc, ví dụ "12 KB", "1,5 MB". */
export function formatSize(bytes: number) {
  if (bytes < 1024 * 1024) return `${Math.max(1, Math.round(bytes / 1024))} KB`;
  return `${(bytes / 1024 / 1024).toLocaleString('vi-VN', { maximumFractionDigits: 1 })} MB`;
}
