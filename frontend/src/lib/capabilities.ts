import { request, requestData } from '@/lib/api';

export type CapabilityKind = 'PRODUCT' | 'PERSONNEL' | 'FINANCE' | 'CONTRACT' | 'DOCUMENT';

export type CapabilityInput = {
  name: string;
  detail: string;
  amount: number | null;
  /** Ngày không có giờ, dạng 2027-01-31. */
  expiresOn: string | null;
};

export type Capability = CapabilityInput & { id: string; kind: CapabilityKind };

export const capabilityApi = {
  list: (kind: CapabilityKind, signal: AbortSignal) =>
    requestData<Capability[]>(`/capabilities?kind=${kind}`, { signal }),
  create: (kind: CapabilityKind, body: CapabilityInput) =>
    requestData<Capability>(`/capabilities?kind=${kind}`, { method: 'POST', body }),
  update: (id: string, body: CapabilityInput) =>
    requestData<Capability>(`/capabilities/${id}`, { method: 'PUT', body }),
  remove: (id: string) => request<void>(`/capabilities/${id}`, { method: 'DELETE' }),
};
