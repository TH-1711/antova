import type { HubMember } from '@/lib/hubs';
import type { Task } from '@/lib/tasks';

type Props = { tasks: Task[]; members: HubMember[]; skipped: string[]; onToggle: (id: string) => void };

/** Chọn sẵn mọi task, bỏ bớt được. */
export function TaskPick({ tasks, members, skipped, onToggle }: Props) {
  if (tasks.length === 0) {
    return <p className="text-muted">Chưa có task nào chờ gửi.</p>;
  }
  return (
    <ul className="divide-line grid divide-y">
      {tasks.map((task) => (
        <li key={task.id}>
          <label className="flex min-h-11 items-start gap-3 py-2">
            <input
              type="checkbox"
              className="accent-navy mt-1 size-4 shrink-0"
              checked={!skipped.includes(task.id)}
              onChange={() => onToggle(task.id)}
            />
            <span className="min-w-0 wrap-break-word">
              <span className="block font-semibold">{task.title}</span>
              <span className="text-muted block text-sm">
                {members.find((m) => m.agent.departmentId === task.departmentId)?.agent.departmentName}
              </span>
            </span>
          </label>
        </li>
      ))}
    </ul>
  );
}
