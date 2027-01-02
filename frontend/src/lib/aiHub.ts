import { requestData, type AiRun } from '@/lib/api';

export type Citation = { page: number; quote: string };
export type DraftKind = 'COVER_LETTER' | 'CAPABILITY' | 'TECHNICAL' | 'PERSONNEL';

export type Draft = AiRun & {
  bidId: string;
  kind: DraftKind;
  /** Mục hồ sơ của bản này, trống khi gói không dùng danh mục. */
  dossierItemId?: string | null;
  content: string | null;
  citations: Citation[];
  review: 'WAITING' | 'APPROVED' | 'REJECTED';
  reviewNote: string | null;
};

export type Question = AiRun & {
  bidId: string;
  text: string;
  answer: string | null;
  /** Rỗng khi TovaBot không tìm thấy căn cứ. */
  citations: Citation[];
};

/** HSMT dạng chữ đã nạp. pageCount là 0 khi chưa nạp. */
export type TenderDocument = { pageCount: number; updatedAt: string | null };

/** pageCount là số trang có chữ, nên page có thể lớn hơn pageCount. */
export type DocumentPage = { page: number; text: string; pageCount: number };

const documentPath = (tenderId: string) => `/tenders/${encodeURIComponent(tenderId)}/document`;

export const aiHubApi = {
  document: (tenderId: string, signal: AbortSignal) =>
    requestData<TenderDocument>(documentPath(tenderId), { signal }),
  saveDocument: (tenderId: string, content: string) =>
    requestData<TenderDocument>(documentPath(tenderId), { method: 'PUT', body: { content } }),
  documentPage: (tenderId: string, page: number, signal: AbortSignal) =>
    requestData<DocumentPage>(`${documentPath(tenderId)}/pages/${page}`, { signal }),
  drafts: (bidId: string, signal: AbortSignal) => requestData<Draft[]>(`/bids/${bidId}/drafts`, { signal }),
  requestDraft: (bidId: string, kind: DraftKind) =>
    requestData<Draft>(`/bids/${bidId}/drafts`, { method: 'POST', body: { kind } }),
  reviewDraft: (id: string, body: { approved: boolean; note: string }) =>
    requestData<Draft>(`/drafts/${id}`, { method: 'PATCH', body }),
  questions: (bidId: string, signal: AbortSignal) =>
    requestData<Question[]>(`/bids/${bidId}/questions`, { signal }),
  ask: (bidId: string, text: string) =>
    requestData<Question>(`/bids/${bidId}/questions`, { method: 'POST', body: { text } }),
};
