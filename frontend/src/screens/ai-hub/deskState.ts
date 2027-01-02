import type { Agent } from '@/lib/agentApi';
import type { Task, TaskStatus } from '@/lib/tasks';

/** Thứ tự cần người xử lý: việc đứng trước được nêu trên bàn của agent. */
const URGENCY: TaskStatus[] = ['FAILED', 'BLOCKED', 'NEEDS_ANSWER', 'REVIEW', 'PROPOSED', 'RUNNING', 'QUEUED', 'DONE'];

/** Task còn hiệu lực của một phòng, việc gấp đứng trước. */
export const tasksFor = (tasks: readonly Task[], departmentId: string) =>
  tasks
    .filter((t) => t.departmentId === departmentId && t.status !== 'OBSOLETE')
    .sort((a, b) => URGENCY.indexOf(a.status) - URGENCY.indexOf(b.status));

export type Todo = { task: Task; action: string };

/** Việc người đang đăng nhập làm được ngay. */
function actionFor(task: Task) {
  if (task.status === 'PROPOSED' && task.canApprove) return 'Duyệt gửi';
  if (task.status === 'REVIEW' && task.canApprove) return 'Xem và duyệt';
  if (task.status === 'NEEDS_ANSWER' && task.canWork) return 'Trả lời';
  if (task.status === 'FAILED' && (task.canWork || task.canApprove)) return 'Xử lý lỗi';
  if (task.status === 'BLOCKED' && task.canWork) return 'Xem lý do';
  return null;
}

export const todos = (tasks: readonly Task[]): Todo[] =>
  [...tasks]
    .sort((a, b) => URGENCY.indexOf(a.status) - URGENCY.indexOf(b.status))
    .flatMap((task) => {
      const action = actionFor(task);
      return action ? [{ task, action }] : [];
    });

/** Còn việc AI sắp hoặc đang chạy thì hỏi lại. Agent tắt thì task nằm chờ người làm, không hỏi. */
export const isWorking = (tasks: readonly Task[], agents: readonly Agent[]) =>
  tasks.some(
    (t) =>
      t.status === 'RUNNING' ||
      (t.status === 'QUEUED' && agents.some((a) => a.departmentId === t.departmentId && a.enabled)),
  );

/** Task đang đợi người: duyệt gửi, trả lời, duyệt kết quả, hoặc gỡ chỗ kẹt. */
export const waitingOn = <T extends { status: string }>(tasks: readonly T[]) =>
  tasks.filter((t) => ['PROPOSED', 'NEEDS_ANSWER', 'REVIEW', 'BLOCKED', 'FAILED'].includes(t.status));
