import { requestData } from '@/lib/api';
import type { Capability, CapabilityKind } from '@/lib/capabilities';
import type { Task } from '@/lib/tasks';

/** Số liệu của gói. capabilityId trống là nhập tay. */
export type HubFact = {
  capabilityId: string | null;
  kind: CapabilityKind;
  name: string;
  detail: string;
  amount: number | null;
  expiresOn: string | null;
};

/** version bằng 0 là chưa chốt. */
export type HubFacts = { version: number; confirmedAt: string | null; items: HubFact[] };

export type Unclaimed = {
  departmentCode: string;
  departmentName: string;
  requirements: { name: string; condition: string; page: number }[];
};

export const FACT_KINDS: Record<Capability['kind'], string> = {
  PRODUCT: 'Hàng hóa',
  PERSONNEL: 'Nhân sự',
  FINANCE: 'Tài chính',
  CONTRACT: 'Hợp đồng tương tự',
  DOCUMENT: 'Giấy tờ',
};

const path = (bidId: string, part: string) => `/hubs/${encodeURIComponent(bidId)}/${part}`;

export const sendApi = {
  facts: (bidId: string, signal: AbortSignal) => requestData<HubFacts>(path(bidId, 'facts'), { signal }),
  confirmFacts: (bidId: string, items: (Partial<HubFact> | { capabilityId: string })[]) =>
    requestData<HubFacts>(path(bidId, 'facts'), { method: 'PUT', body: { items } }),
  unclaimed: (bidId: string, signal: AbortSignal) =>
    requestData<Unclaimed[]>(path(bidId, 'unclaimed'), { signal }),
  assign: (bidId: string, departmentCode: string, departmentId: string) =>
    requestData<Task>(path(bidId, 'unclaimed-tasks'), { method: 'POST', body: { departmentCode, departmentId } }),
  dispatch: (bidId: string, taskIds: string[]) =>
    requestData<Task[]>(path(bidId, 'dispatches'), { method: 'POST', body: { taskIds } }),
};
