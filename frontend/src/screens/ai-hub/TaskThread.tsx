import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextAreaField } from '@/components/TextAreaField';
import { formatDateTime } from '@/lib/format';
import { taskApi, type Task } from '@/lib/tasks';
import { useSubmit } from '@/lib/useSubmit';

const KINDS: Record<string, string> = { QUESTION: 'Hỏi', ANSWER: 'Trả lời', RETURN: 'Yêu cầu sửa', SYSTEM: 'Hệ thống' };

type Props = { task: Task; onChanged: () => void };

function MessageForm({ task, onChanged }: Props) {
  const answering = task.status === 'NEEDS_ANSWER' && task.canWork;
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await taskApi.message(task.id, String(form.get('content') ?? ''));
    onChanged();
  });
  return (
    // Gửi xong danh sách dài thêm một dòng, key đổi theo để ô nhập trống lại.
    <form key={task.messages.length} onSubmit={(e) => void onSubmit(e)} className="grid gap-2">
      <TextAreaField
        label={answering ? 'Trả lời câu hỏi của agent' : 'Nhắn trong task'}
        name="content"
        rows={2}
        required
        maxLength={2000}
        error={fields.content}
      />
      {error && <Alert>{error}</Alert>}
      <div>
        <Button type="submit" busy={pending}>
          {answering ? 'Gửi trả lời' : 'Gửi'}
        </Button>
      </div>
    </form>
  );
}

export function TaskThread({ task, onChanged }: Props) {
  return (
    <div className="border-line grid gap-2 border-t pt-3">
      <h3 className="font-semibold">Thảo luận</h3>
      {task.messages.length === 0 && <p className="text-muted">Chưa có trao đổi nào.</p>}
      <ul className="grid gap-2">
        {task.messages.map((m) => (
          <li key={m.id} className="rounded-control bg-canvas min-w-0 px-3 py-2">
            <p className="text-muted text-sm">
              {[m.authorName, KINDS[m.kind], formatDateTime(m.createdAt)].filter(Boolean).join(' · ')}
            </p>
            <p className="whitespace-pre-wrap wrap-break-word">{m.body}</p>
          </li>
        ))}
      </ul>
      {(task.canWork || task.canApprove) && <MessageForm task={task} onChanged={onChanged} />}
    </div>
  );
}
