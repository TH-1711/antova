import { requestData } from '@/lib/api';

export type AgentSettings = {
  name: string;
  /** Tên hình trong components/Icon, danh mục do backend giữ. */
  icon: string;
  description: string;
  actions: string[];
  dataScopes: string[];
  tools: string[];
  steps: string[];
  rules: string;
  ownerUserId: string | null;
  enabled: boolean;
};

export type Agent = AgentSettings & {
  departmentId: string;
  departmentCode: string;
  departmentName: string;
  departmentActive: boolean;
  ownerName: string | null;
  /** Người đang đăng nhập có được sửa agent này. */
  editable: boolean;
};

export const agentApi = {
  list: (signal: AbortSignal) => requestData<Agent[]>('/agents', { signal }),
  save: (departmentId: string, body: AgentSettings) =>
    requestData<Agent>(`/agents/${encodeURIComponent(departmentId)}`, { method: 'PUT', body }),
};
