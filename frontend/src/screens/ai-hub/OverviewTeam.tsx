import { Link } from 'react-router';
import { DeptIcon } from '@/components/DeptIcon';
import { EmptyState } from '@/components/EmptyState';
import { Icon, type IconName } from '@/components/Icon';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Agent } from '@/lib/agentApi';
import { hubLink } from '@/lib/hubs';
import type { Task, TaskStatus } from '@/lib/tasks';

/** Trạng thái của một agent suy từ task của nó, cái cần người xử lý đứng trước. */
function stateOf(tasks: readonly Task[]) {
  const has = (...states: TaskStatus[]) => tasks.some((t) => states.includes(t.status));
  if (tasks.length === 0) return { label: 'Chưa có task', tone: 'neutral' } as const;
  if (has('BLOCKED', 'FAILED')) return { label: 'Đang kẹt', tone: 'danger' } as const;
  if (has('PROPOSED', 'NEEDS_ANSWER', 'REVIEW')) return { label: 'Cần xử lý', tone: 'warning' } as const;
  if (has('QUEUED', 'RUNNING')) return { label: 'Đang làm', tone: 'info' } as const;
  return { label: 'Hoàn thành', tone: 'success' } as const;
}

function Row({ bidId, agent, tasks }: { bidId: string; agent: Agent; tasks: readonly Task[] }) {
  const state = stateOf(tasks);
  const done = tasks.filter((t) => t.status === 'DONE').length;
  return (
    <li>
      <Link
        to={hubLink(bidId, { tab: 'tasks', dept: agent.departmentId })}
        className="hover:bg-canvas rounded-control flex items-center gap-3 px-1 py-3"
      >
        <DeptIcon code={agent.departmentCode} icon={agent.icon as IconName} />
        <span className="min-w-0 flex-1">
          <span className="block truncate font-semibold">{agent.name}</span>
          <span className="text-muted block truncate">
            {tasks.map((t) => t.title).join(', ') || agent.departmentName}
          </span>
          <span className="text-muted block truncate text-xs">{agent.ownerName ?? 'Chưa có người phụ trách'}</span>
        </span>
        <span className="grid shrink-0 justify-items-end gap-1">
          <Tag tone={state.tone}>{state.label}</Tag>
          <span className="text-muted text-xs tabular-nums">
            {done}/{tasks.length} task
          </span>
        </span>
        <span className="text-muted -rotate-90">
          <Icon name="chevron" />
        </span>
      </Link>
    </li>
  );
}

type Props = { bidId: string; team: readonly Agent[]; tasks: readonly Task[] };

export function OverviewTeam({ bidId, team, tasks }: Props) {
  return (
    <Panel title="Đội Agent">
      {team.length === 0 && <EmptyState title="Chưa có agent trong đội" />}
      <ul className="divide-line grid grid-cols-[minmax(0,1fr)] divide-y">
        {team.map((agent) => (
          <Row
            key={agent.departmentId}
            bidId={bidId}
            agent={agent}
            tasks={tasks.filter((t) => t.departmentId === agent.departmentId && t.status !== 'OBSOLETE')}
          />
        ))}
      </ul>
    </Panel>
  );
}
