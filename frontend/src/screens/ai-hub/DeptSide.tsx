import type { Agent } from '@/lib/agentApi';
import type { Task } from '@/lib/tasks';
import { tasksFor } from './deskState';
import { DeptTasks } from './DeptTasks';
import { TaskDetail } from './TaskDetail';

type Props = {
  agents: Agent[];
  tasks: Task[];
  dept: string;
  taskId: string | null;
  linkTo: (departmentId: string, taskId?: string) => string;
  onChanged: () => void;
};

/** Phần cột phải của bàn đang chọn: danh sách task của phòng và task đang mở. */
export function DeptSide({ agents, tasks, dept, taskId, linkTo, onChanged }: Props) {
  const own = tasksFor(tasks, dept);
  const openId = taskId ?? own[0]?.id;
  const nameOf = (id: string | null) => agents.find((a) => a.departmentId === id)?.departmentName ?? '';
  const listed = tasks.find((t) => t.id === openId);
  return (
    <>
      <DeptTasks title={`Task của phòng ${nameOf(dept)}`} tasks={own} openId={openId} linkTo={(id) => linkTo(dept, id)} />
      {openId && (
        <TaskDetail
          key={openId}
          taskId={openId}
          version={listed?.status ?? ''}
          nameOf={nameOf}
          onChanged={onChanged}
        />
      )}
    </>
  );
}
