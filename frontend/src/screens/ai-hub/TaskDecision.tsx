import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { TextAreaField } from '@/components/TextAreaField';
import { taskApi, type Decision, type Task } from '@/lib/tasks';
import { useAction } from '@/lib/useAction';
import { RerunButton } from './RerunButton';

type Props = { task: Task; onChanged: () => void };
type Act = { pending: boolean; send: (call: () => Promise<unknown>) => void };

function Review({ task, pending, send }: Act & { task: Task }) {
  const [comment, setComment] = useState('');
  const decide = (decision: Decision) => send(() => taskApi.review(task.id, decision, comment));
  return (
    <div className="grid gap-2">
      <TextAreaField
        label="Nhận xét"
        hint="Bắt buộc khi yêu cầu sửa hoặc không phù hợp."
        maxLength={2000}
        value={comment}
        onChange={(e) => setComment(e.target.value)}
      />
      <div className="flex flex-wrap gap-2">
        <Button variant="primary" busy={pending} onClick={() => decide('APPROVE')}>
          Phù hợp, đóng task
        </Button>
        <Button disabled={pending || !comment.trim()} onClick={() => decide('RETURN')}>
          Yêu cầu chỉnh sửa
        </Button>
        <Button disabled={pending || !comment.trim()} onClick={() => decide('REJECT')}>
          Không phù hợp
        </Button>
      </div>
    </div>
  );
}

/** Nút quyết định theo trạng thái và quyền của người đang xem. */
export function TaskDecision({ task, onChanged }: Props) {
  const { pending, error, run } = useAction();
  const send = (call: () => Promise<unknown>) =>
    void run(async () => {
      await call();
      onChanged();
    });
  const closable = task.canApprove && task.status !== 'DONE' && task.status !== 'OBSOLETE';

  return (
    <div className="grid gap-2">
      {task.status === 'REVIEW' && task.canApprove && <Review task={task} pending={pending} send={send} />}
      {error && <Alert>{error}</Alert>}
      <div className="flex flex-wrap items-start gap-2">
        {task.status === 'PROPOSED' && task.canApprove && (
          <Button variant="primary" busy={pending} onClick={() => send(() => taskApi.dispatch(task.id))}>
            Duyệt gửi
          </Button>
        )}
        <RerunButton task={task} pending={pending} onRerun={() => send(() => taskApi.rerun(task.id))} />
        {closable && (
          <ConfirmButton
            label={`Bỏ task ${task.title}`}
            question="Task bị bỏ thì không mở lại được."
            busy={pending}
            onConfirm={() => send(() => taskApi.cancel(task.id))}
          >
            Bỏ task
          </ConfirmButton>
        )}
      </div>
    </div>
  );
}
