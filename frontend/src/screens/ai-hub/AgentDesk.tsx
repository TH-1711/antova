import { Link } from 'react-router';
import { DeptIcon } from '@/components/DeptIcon';
import { Icon, type IconName } from '@/components/Icon';
import { Tag } from '@/components/Tag';
import type { Agent } from '@/lib/agentApi';
import { TASK_STATES, type Task } from '@/lib/tasks';

/** Câu mô tả agent đang làm gì, theo việc gấp nhất trên bàn. */
function activity(agent: Agent, task?: Task) {
  if (!agent.enabled) return { icon: 'x' as const, text: 'Agent đang tắt, phòng tự làm' };
  if (!task) return { icon: 'clock' as const, text: 'Không có việc cho gói này' };
  const text = task.status === 'FAILED' ? (task.failureReason ?? task.title) : task.title;
  return { icon: TASK_STATES[task.status].icon, text };
}

type Props = { agent: Agent; tasks: Task[]; to: string; selected: boolean };

/** Một agent là một bàn làm việc. tasks đã xếp việc gấp đứng trước. */
export function AgentDesk({ agent, tasks, to, selected }: Props) {
  const top = tasks[0];
  const { icon, text } = activity(agent, top);
  const state = top ? TASK_STATES[top.status] : null;
  const failed = top?.status === 'FAILED' || top?.status === 'BLOCKED';
  const border = selected ? 'border-primary border-2' : failed ? 'border-danger' : 'border-line';
  return (
    <li className={`rounded-panel bg-surface grid min-w-0 content-start justify-items-center gap-2 border p-4 text-center ${border}`}>
      <DeptIcon code={agent.departmentCode} icon={agent.icon as IconName} size="lg" />
      <h2 className="wrap-break-word">{agent.departmentName}</h2>
      <p className="text-muted">{agent.ownerName ?? 'Chưa có người phụ trách'}</p>
      {state ? <Tag tone={state.tone}>{state.label}</Tag> : <Tag>Rảnh</Tag>}
      <p className="rounded-panel border-line bg-canvas flex min-h-16 w-full items-center justify-center gap-2 border px-3 py-2">
        <span className={top?.status === 'RUNNING' ? 'motion-safe:animate-pulse' : ''}>
          <Icon name={icon} />
        </span>
        <span className="line-clamp-2 min-w-0 wrap-break-word">{text}</span>
      </p>
      <Link
        to={to}
        aria-current={selected ? 'true' : undefined}
        className="rounded-control border-control hover:border-primary inline-flex min-h-10 items-center border px-4 font-semibold"
      >
        {`Mở task (${tasks.length})`}
        <span className="sr-only">{` của phòng ${agent.departmentName}`}</span>
      </Link>
    </li>
  );
}
