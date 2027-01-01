import { request, requestData, type AiRun, type Page } from '@/lib/api';

export type RiskWarning = {
  id: string;
  title: string;
  detail: string;
  severity: 'HIGH' | 'MEDIUM' | 'LOW';
  lossCaseTitle: string;
  page: number;
  quote: string;
};

export type RiskScan = AiRun & { bidId: string; warnings: RiskWarning[] };

export type LossCaseInput = { title: string; category: string; reason: string; lesson: string };
/** shared là ca dùng chung, công ty không xóa được. */
export type LossCase = LossCaseInput & { id: string; shared: boolean };

export type LossCaseCount = { category: string; count: number };

export const riskApi = {
  lossCaseCounts: (signal: AbortSignal) => requestData<LossCaseCount[]>('/loss-cases/counts', { signal }),
  scans: (bidId: string, signal: AbortSignal) => requestData<RiskScan[]>(`/bids/${bidId}/risk-scans`, { signal }),
  requestScan: (bidId: string) => requestData<RiskScan>(`/bids/${bidId}/risk-scans`, { method: 'POST' }),
  lossCases: (page: number, signal: AbortSignal) =>
    request<Page<LossCase>>(`/loss-cases?page=${page}`, { signal }),
  createLossCase: (body: LossCaseInput) => requestData<LossCase>('/loss-cases', { method: 'POST', body }),
  removeLossCase: (id: string) => request<void>(`/loss-cases/${id}`, { method: 'DELETE' }),
};
