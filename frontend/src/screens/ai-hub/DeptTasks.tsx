import { Link } from 'react-router';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { TASK_STATES, type Task } from '@/lib/tasks';

type Props = { title: string; tasks: Task[]; openId?: string; linkTo: (taskId: string) => string };

/** Các task của phòng đang chọn. Chỉ có một task thì không cần danh sách, trừ khi phòng chưa có task. */
export function DeptTasks({ title, tasks, openId, linkTo }: Props) {
  if (tasks.length === 1) return null;
  return (
    <Panel title={title}>
      {tasks.length === 0 && <p className="text-muted">Phòng này chưa có task cho gói đang chọn.</p>}
      <ul className="grid gap-1">
        {tasks.map((task) => (
          <li key={task.id}>
            <Link
              to={linkTo(task.id)}
              aria-current={task.id === openId ? 'true' : undefined}
              className="rounded-control aria-[current]:bg-wash hover:bg-wash flex min-h-10 flex-wrap items-center justify-between gap-2 px-2 py-1"
            >
              <span className="min-w-0 wrap-break-word">{task.title}</span>
              <Tag tone={TASK_STATES[task.status].tone}>{TASK_STATES[task.status].label}</Tag>
            </Link>
          </li>
        ))}
      </ul>
    </Panel>
  );
}
