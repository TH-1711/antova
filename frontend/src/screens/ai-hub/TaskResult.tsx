import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextAreaField } from '@/components/TextAreaField';
import { taskApi, type Task, type TaskStatus } from '@/lib/tasks';
import { useSubmit } from '@/lib/useSubmit';

/** Trạng thái mà phòng nhận được tự nộp hoặc sửa kết quả, khớp với backend. */
const EDITABLE: TaskStatus[] = ['QUEUED', 'NEEDS_ANSWER', 'REVIEW', 'FAILED', 'BLOCKED'];

type Props = { task: Task; onChanged: () => void };

function ResultForm({ task, onChanged }: Props) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await taskApi.submit(task.id, String(form.get('content') ?? ''));
    onChanged();
  });
  return (
    <form onSubmit={(e) => void onSubmit(e)} className="grid gap-2">
      <TextAreaField
        label="Bản nháp kết quả"
        name="content"
        rows={8}
        required
        maxLength={20000}
        defaultValue={task.result ?? ''}
        error={fields.content}
      />
      {error && <Alert>{error}</Alert>}
      <div>
        <Button type="submit" busy={pending}>
          {task.status === 'REVIEW' ? 'Lưu bản sửa' : 'Nộp chờ duyệt'}
        </Button>
      </div>
    </form>
  );
}

export function TaskResult({ task, onChanged }: Props) {
  if (task.canWork && EDITABLE.includes(task.status)) {
    // Agent vừa viết lại thì ô nhập phải nạp bản mới.
    return <ResultForm key={`${task.id}:${task.result ?? ''}`} task={task} onChanged={onChanged} />;
  }
  if (!task.result) return null;
  return (
    <div className="grid gap-1">
      <h3 className="font-semibold">Kết quả</h3>
      <p className="whitespace-pre-wrap wrap-break-word">{task.result}</p>
    </div>
  );
}
