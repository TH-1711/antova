import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import type { Task } from '@/lib/tasks';

type Props = { task: Task; pending: boolean; onRerun: () => void };

const STUCK = ['QUEUED', 'FAILED', 'BLOCKED'];

/** Task kẹt thì chạy lại ngay. Task đã có bài thì hỏi lại trước, vì tốn một lượt AI. */
export function RerunButton({ task, pending, onRerun }: Props) {
  const involved = task.canWork || task.canApprove;
  if (STUCK.includes(task.status) && involved) {
    return (
      <Button disabled={pending} onClick={onRerun}>
        Chạy lại agent
      </Button>
    );
  }
  const redoable = (task.status === 'REVIEW' && involved) || (task.status === 'DONE' && task.canApprove);
  if (!redoable) return null;
  return (
    <ConfirmButton
      danger={false}
      label={`Chạy lại agent cho task ${task.title}`}
      question="Chạy lại tốn một lượt AI. Bản đã duyệt vẫn nằm trong hồ sơ tới khi bản mới được duyệt."
      busy={pending}
      busyLabel="Đang gửi…"
      onConfirm={onRerun}
    >
      Chạy lại agent
    </ConfirmButton>
  );
}
