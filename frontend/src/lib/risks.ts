import { request, requestData, type AiRun, type Page } from '@/lib/api';

/** Vì sao trượt, khớp enum LossCause của backend. */
export type LossCause = 'LACK_CAPACITY' | 'MISSING_DOCUMENT' | 'NOT_PROVEN' | 'PRICE' | 'UNKNOWN';
/** Văn bản nói vì sao trượt. */
export type LossSource = { document: string; page: number | null; quote: string };
type LossText = { title: string; category: string; reason: string; lesson: string };

/** Căn cứ của một cảnh báo. requirement trống khi không chắc câu trích thuộc yêu cầu nào. */
export type RiskExplanation = {
  lossCase: LossText & { id: string };
  requirement: { name: string; condition: string; page: number; quote: string } | null;
  sameCategory: boolean;
  checks: string[];
};

export type RiskWarning = {
  id: string;
  title: string;
  detail: string;
  severity: 'HIGH' | 'MEDIUM' | 'LOW';
  lossCaseTitle: string;
  page: number;
  quote: string;
  /** Chỉ có khi đọc từng lần quét, danh sách trả null. */
  explanation?: RiskExplanation | null;
};

export type RiskScan = AiRun & { bidId: string; warnings: RiskWarning[] };

/** Ca nhập tay chỉ cần bốn ô chữ. Từ bidId trở đi dùng khi ghi lý do của gói đã trượt. */
export type LossCaseInput = LossText & {
  bidId?: string;
  cause?: LossCause;
  requirementId?: string;
  requirementName?: string;
  requirementGroup?: string;
  missedClarification?: boolean;
  source?: LossSource;
};
/** Yêu cầu đã trượt, chép lúc ghi ca. page và quote trống khi người dùng tự nhập. */
type LostRequirement = {
  name: string;
  condition: string | null;
  group: string | null;
  page: number | null;
  quote: string | null;
  /** Kết quả chấm trước khi nộp. */
  scoredAs: 'dat' | 'khong_dat' | 'chua_ro' | null;
};
/** shared là ca dùng chung, công ty không xóa được. */
export type LossCase = LossText & {
  id: string;
  shared: boolean;
  bidId: string | null;
  cause: LossCause | null;
  missedClarification: boolean;
  requirement: LostRequirement | null;
  source: LossSource | null;
};
/** Ca cũ liên quan tới các yêu cầu của một gói thầu. */
export type LossMatch = { lossCase: LossCase; matchedBy: 'METRIC' | 'GROUP'; requirementIds: string[] };

export type LossCaseCount = { category: string; count: number };

export const riskApi = {
  lossCaseCounts: (signal: AbortSignal) => requestData<LossCaseCount[]>('/loss-cases/counts', { signal }),
  scans: (bidId: string, signal: AbortSignal) => requestData<RiskScan[]>(`/bids/${bidId}/risk-scans`, { signal }),
  scan: (id: string, signal: AbortSignal) => requestData<RiskScan>(`/risk-scans/${id}`, { signal }),
  requestScan: (bidId: string) => requestData<RiskScan>(`/bids/${bidId}/risk-scans`, { method: 'POST' }),
  lossCases: (page: number, signal: AbortSignal) =>
    request<Page<LossCase>>(`/loss-cases?page=${page}`, { signal }),
  /** Một gói có tối đa một ca cho mỗi yêu cầu, nên 100 là đủ. */
  casesOfBid: (bidId: string, signal: AbortSignal) =>
    request<Page<LossCase>>(`/loss-cases?bidId=${encodeURIComponent(bidId)}&perPage=100`, { signal }).then((r) => r.data),
  matches: (tenderId: string, signal: AbortSignal) =>
    requestData<LossMatch[]>(`/tenders/${encodeURIComponent(tenderId)}/loss-matches`, { signal }),
  createLossCase: (body: LossCaseInput) => requestData<LossCase>('/loss-cases', { method: 'POST', body }),
  removeLossCase: (id: string) => request<void>(`/loss-cases/${id}`, { method: 'DELETE' }),
};
