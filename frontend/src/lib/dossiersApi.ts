import { request, requestData } from '@/lib/api';
import type { DossierStage } from '@/lib/dossiers';

export type BidFile = { id: string; fileName: string; contentType: string; sizeBytes: number; uploadedAt: string };

const bidPath = (bidId: string) => `/bids/${encodeURIComponent(bidId)}`;

/** Giai đoạn và file của một hồ sơ. Hồ sơ là một gói đang dự thầu. */
export const dossiersApi = {
  stage: (bidId: string, signal: AbortSignal) =>
    requestData<{ stage: DossierStage }>(`${bidPath(bidId)}/stage`, { signal }).then((r) => r.stage),
  files: (bidId: string, signal: AbortSignal) => requestData<BidFile[]>(`${bidPath(bidId)}/files`, { signal }),
  removeFile: (bidId: string, fileId: string) =>
    request<void>(`${bidPath(bidId)}/files/${encodeURIComponent(fileId)}`, { method: 'DELETE' }),
};
