import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DeptIcon } from '@/components/DeptIcon';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { useSession } from '@/lib/session';
import { taskApi, type Task } from '@/lib/tasks';
import { useAction } from '@/lib/useAction';

type Props = { bidId: string; tasks: Task[]; onChanged: () => void; onNewTask: () => void };

function Counts({ tasks }: { tasks: Task[] }) {
  const count = (...states: Task['status'][]) => tasks.filter((t) => states.includes(t.status)).length;
  const failed = count('FAILED', 'BLOCKED');
  return (
    <p className="flex flex-wrap gap-2">
      {failed > 0 && <Tag tone="danger">{`${failed} lỗi hoặc kẹt`}</Tag>}
      <Tag tone="warning">{`${count('REVIEW', 'NEEDS_ANSWER', 'PROPOSED')} chờ người`}</Tag>
      <Tag tone="info">{`${count('QUEUED', 'RUNNING')} đang làm`}</Tag>
      <Tag tone="success">{`${count('DONE')} đã đóng`}</Tag>
    </p>
  );
}

/** AI Manager: tóm tắt gói đang chọn, đề xuất task từ HSMT, giao task mới. */
export function ManagerPanel({ bidId, tasks, onChanged, onNewTask }: Props) {
  const role = useSession()?.user.role;
  const { pending, error, run } = useAction();
  const [note, setNote] = useState('');

  const plan = () =>
    void run(async () => {
      const created = await taskApi.plan(bidId);
      setNote(created.length > 0 ? `Đã đề xuất ${created.length} task, chờ bạn duyệt gửi.` : 'Các phòng đã có task cho gói này.');
      onChanged();
    });

  return (
    <Panel>
      <div className="grid gap-3">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex min-w-0 items-center gap-3">
            <DeptIcon code="MANAGER" icon="bot" />
            <div>
              <h2>AI Manager</h2>
              <Counts tasks={tasks} />
            </div>
          </div>
          <div className="flex flex-wrap gap-2">
            {role !== 'STAFF' && <Button onClick={onNewTask}>Giao task</Button>}
            {role === 'ADMIN' && (
              <Button variant="primary" busy={pending} onClick={plan}>
                Đề xuất task từ HSMT
              </Button>
            )}
          </div>
        </div>
        {error && <Alert>{error}</Alert>}
        <p role="status" className="text-muted empty:hidden">
          {note}
        </p>
      </div>
    </Panel>
  );
}
