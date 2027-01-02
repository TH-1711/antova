import { request, type Page } from '@/lib/api';

export type InfoRequest = {
  id: string;
  bidId: string;
  agent: string;
  status: 'OPEN' | 'ANSWERED' | 'CANCELLED';
  questions: { capabilityKind: string; question: string; page: number | null }[];
  createdAt: string;
  answeredAt: string | null;
};

export const infoRequestApi = {
  list: (signal: AbortSignal) => request<Page<InfoRequest>>('/info-requests?perPage=100', { signal }),
};
