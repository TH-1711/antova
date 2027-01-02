import type { Agent, AgentSettings } from '@/lib/agentApi';
import { request, requestData, type Page } from '@/lib/api';
import type { Bid } from '@/lib/bids';
import type { Member } from '@/lib/departments';
import type { TaskStatus } from '@/lib/tasks';

export type HubMember = { agent: Agent; inTeam: boolean };

/** created sai là gói chưa tạo Hub, members khi đó là đội suy từ cấu hình mẫu. */
export type Hub = { bidId: string; created: boolean; members: HubMember[] };

export type HubSummary = {
  bid: Bid;
  created: boolean;
  agents: number;
  /** Số task theo trạng thái, chỉ đếm task người đang đăng nhập xem được. */
  tasks: Partial<Record<TaskStatus, number>>;
  stuck: number;
};

export type TeamTemplate = { code: string; label: string; departmentCodes: string[] };

export type NewHub = { bidId: string; agents: { departmentId: string; config?: AgentSettings }[] };

/** Chỗ kẹt của một gói: task Lỗi hoặc Đang kẹt, chỉ tính khi còn đang soạn. Cả app đếm theo hàm này. */
export const stuckOf = ({ bid, stuck }: Pick<HubSummary, 'bid' | 'stuck'>) => (bid.status === 'PREPARING' ? stuck : 0);

export function hubLink(bidId: string, params?: Record<string, string>) {
  const query = new URLSearchParams(params).toString();
  return `/ai-hub/${encodeURIComponent(bidId)}${query && `?${query}`}`;
}

const path = (bidId: string) => `/hubs/${encodeURIComponent(bidId)}`;
const member = (bidId: string, departmentId: string) => `${path(bidId)}/agents/${encodeURIComponent(departmentId)}`;

/** Người đại diện phải thuộc phòng của agent. Người không xem được danh sách thì chỉ thấy người đang đại diện. */
export function representativeOptions(agent: Agent, owner: string | null, members: readonly Member[]) {
  const people = members
    .filter((m) => m.departmentId === agent.departmentId)
    .map((m) => ({ value: m.id, label: m.fullName }));
  if (owner && !people.some((p) => p.value === owner)) {
    people.push({ value: owner, label: agent.ownerName ?? 'Người đang đại diện' });
  }
  return [{ value: '', label: 'Để trống: trưởng phòng' }, ...people];
}

export const hubApi = {
  list: (page: number, signal: AbortSignal, perPage = 20) =>
    request<Page<HubSummary>>(`/hubs?page=${page}&perPage=${perPage}`, { signal }),
  get: (bidId: string, signal: AbortSignal) => requestData<Hub>(path(bidId), { signal }),
  templates: (signal: AbortSignal) => requestData<TeamTemplate[]>('/hubs/templates', { signal }),
  create: (body: NewHub) => requestData<Hub>('/hubs', { method: 'POST', body }),
  save: (bidId: string, departmentId: string, body: AgentSettings) =>
    requestData<Hub>(member(bidId, departmentId), { method: 'PUT', body }),
  remove: (bidId: string, departmentId: string) => request<void>(member(bidId, departmentId), { method: 'DELETE' }),
};
