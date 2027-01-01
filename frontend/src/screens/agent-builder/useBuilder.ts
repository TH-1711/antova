import { agentApi, type Agent } from '@/lib/agentApi';
import type { Option } from '@/lib/agentHub';
import { departmentApi, type Member } from '@/lib/departments';
import { useSession } from '@/lib/session';
import { useQuery } from '@/lib/useQuery';

/** Agent của các phòng và người có thể phụ trách. Chỉ Bid Manager được xem danh sách người. */
export function useBuilder() {
  const admin = useSession()?.user.role === 'ADMIN';
  return useQuery('agent-builder', async (signal) => {
    const [agents, members] = await Promise.all([
      agentApi.list(signal),
      admin ? departmentApi.members(signal) : Promise.resolve<Member[]>([]),
    ]);
    return { agents, members };
  });
}

/** Người không xem được danh sách thì chỉ thấy người đang phụ trách. */
export function ownerOptions(agent: Agent, members: Member[]): Option[] {
  const people = members.map((m) => ({ value: m.id, label: m.fullName }));
  const current = agent.ownerUserId;
  if (current && !people.some((p) => p.value === current)) {
    people.push({ value: current, label: agent.ownerName ?? 'Người đang phụ trách' });
  }
  return [{ value: '', label: 'Để trống: trưởng phòng' }, ...people];
}
