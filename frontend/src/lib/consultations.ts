import { requestData } from '@/lib/api';

export type Consultation = {
  id: string;
  departmentId: string;
  bidId: string | null;
  question: string;
  answer: string;
  found: boolean;
  citations: { title: string; version: number | null; expiresOn: string | null; quote: string }[];
  aiMode: 'MOCK' | 'API' | null;
  createdAt: string;
};

export type KnowledgeDocument = {
  id: string;
  title: string;
  version: number;
  content: string;
  status: 'DRAFT' | 'APPROVED' | 'RETIRED';
  shared: boolean;
  expiresOn: string | null;
  expired: boolean;
  approvedByName: string | null;
  canManage: boolean;
};

export type SharedDocument = { title: string; version: number; expiresOn: string | null };

export type NewDocument = { title: string; content: string; expiresOn: string | null };

const departmentPath = (id: string) => `/departments/${encodeURIComponent(id)}`;
const documentPath = (id: string) => `/department-documents/${encodeURIComponent(id)}`;

export const consultationApi = {
  mine: (departmentId: string, signal: AbortSignal) =>
    requestData<Consultation[]>(`/consultations?departmentId=${encodeURIComponent(departmentId)}`, { signal }),
  ask: (body: { departmentId: string; bidId: string | null; question: string }) =>
    requestData<Consultation>('/consultations', { method: 'POST', body }),
};

export const knowledgeApi = {
  list: (departmentId: string, signal: AbortSignal) =>
    requestData<KnowledgeDocument[]>(`${departmentPath(departmentId)}/documents`, { signal }),
  shared: (departmentId: string, signal: AbortSignal) =>
    requestData<SharedDocument[]>(`${departmentPath(departmentId)}/shared-documents`, { signal }),
  add: (departmentId: string, body: NewDocument) =>
    requestData<KnowledgeDocument>(`${departmentPath(departmentId)}/documents`, { method: 'POST', body }),
  approve: (id: string) => requestData<KnowledgeDocument>(`${documentPath(id)}/approvals`, { method: 'POST' }),
  retire: (id: string) => requestData<KnowledgeDocument>(`${documentPath(id)}/retirements`, { method: 'POST' }),
  share: (id: string, shared: boolean) =>
    requestData<KnowledgeDocument>(documentPath(id), { method: 'PATCH', body: { shared } }),
};
