import { requestData } from '@/lib/api';
import type { DraftKind } from '@/lib/aiHub';

export type DossierItem = {
  id: string;
  position: number;
  name: string;
  kind: 'TEXT' | 'FILE' | 'MIXED' | 'PRICE';
  /** Trống là mục chỉ nhận file. */
  draftKind: DraftKind | null;
  departmentCode: string | null;
  required: boolean;
  removedReason: string | null;
  files: { id: string; fileName: string }[];
};

export type ItemInput = { name: string; required: boolean };

const path = (bidId: string, rest = '') => `/bids/${encodeURIComponent(bidId)}/dossier-items${rest}`;

export const dossierItemApi = {
  list: (bidId: string, signal: AbortSignal) => requestData<DossierItem[]>(path(bidId), { signal }),
  add: (bidId: string, body: ItemInput) => requestData<DossierItem[]>(path(bidId), { method: 'POST', body }),
  restore: (bidId: string, item: DossierItem) =>
    requestData<DossierItem[]>(path(bidId, `/${item.id}`), {
      method: 'PATCH',
      body: { name: item.name, departmentCode: item.departmentCode, required: item.required },
    }),
  remove: (bidId: string, id: string, reason: string) =>
    requestData<unknown>(path(bidId, `/${id}?reason=${encodeURIComponent(reason)}`), { method: 'DELETE' }),
  /** Form có "file". */
  attach: (bidId: string, id: string, form: FormData) =>
    requestData<DossierItem[]>(path(bidId, `/${id}/files`), { method: 'POST', body: form }),
};
