import { requestData } from '@/lib/api';
import type { Role } from '@/lib/session';

export type Department = { id: string; code: string; name: string; active: boolean };

/** departmentId null là chưa được xếp phòng. */
export type Member = { id: string; fullName: string; email: string; role: Role; departmentId: string | null };

export const ROLE_LABELS: Record<Role, string> = { ADMIN: 'Bid Manager', LEAD: 'Trưởng phòng', STAFF: 'Nhân viên' };

export const departmentApi = {
  list: (signal: AbortSignal) => requestData<Department[]>('/departments', { signal }),
  create: (name: string) => requestData<Department>('/departments', { method: 'POST', body: { name } }),
  update: (id: string, body: { name: string; active: boolean }) =>
    requestData<Department>(`/departments/${encodeURIComponent(id)}`, { method: 'PATCH', body }),
  members: (signal: AbortSignal) => requestData<Member[]>('/members', { signal }),
  assign: (id: string, body: { role: Role; departmentId: string | null }) =>
    requestData<Member>(`/members/${encodeURIComponent(id)}`, { method: 'PATCH', body }),
};
