import { Link } from 'react-router';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Agent } from '@/lib/agentApi';
import { TASK_STATES } from '@/lib/tasks';
import type { Todo } from './deskState';

type Props = { todos: Todo[]; agents: Agent[]; linkTo: (departmentId: string, taskId: string) => string };

export function TodoPanel({ todos, agents, linkTo }: Props) {
  const nameOf = (id: string) => agents.find((a) => a.departmentId === id)?.departmentName ?? '';
  return (
    <Panel title="Cần bạn xử lý">
      {todos.length === 0 && <p className="text-muted">Không có việc nào đang chờ bạn.</p>}
      <ul className="divide-line grid divide-y">
        {todos.map(({ task, action }) => (
          <li key={task.id} className="grid gap-1 py-2 first:pt-0 last:pb-0">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <Tag tone={TASK_STATES[task.status].tone} icon={TASK_STATES[task.status].icon}>
                {nameOf(task.departmentId)}
              </Tag>
              <Link
                to={linkTo(task.departmentId, task.id)}
                className="text-primary inline-flex min-h-10 items-center font-semibold hover:underline"
              >
                {action}
              </Link>
            </div>
            <p className="wrap-break-word">{task.title}</p>
          </li>
        ))}
      </ul>
    </Panel>
  );
}
