import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextAreaField } from '@/components/TextAreaField';
import { formatDateTime } from '@/lib/format';
import { saveBlob } from '@/lib/saveBlob';
import { taskApi, type Task } from '@/lib/tasks';
import { useAction } from '@/lib/useAction';
import { useSubmit } from '@/lib/useSubmit';

const KINDS: Record<string, string> = { QUESTION: 'Hỏi', ANSWER: 'Trả lời', RETURN: 'Yêu cầu sửa', SYSTEM: 'Hệ thống' };

type Props = { task: Task; onChanged: () => void };

function MessageForm({ task, onChanged }: Props) {
  const answering = task.status === 'NEEDS_ANSWER' && task.canWork;
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    const file = form.get('file');
    if (file instanceof File && file.size > 0) await taskApi.answer(task.id, form);
    else await taskApi.message(task.id, String(form.get('content') ?? ''));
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
      <label className="grid gap-1.5 text-sm font-semibold">
        Đính kèm file (PDF hoặc TXT, không bắt buộc)
        <input type="file" name="file" accept=".pdf,.txt" className="min-h-11 font-normal" />
      </label>
      <p className="text-muted text-sm">File không vào bộ hồ sơ. Trang scan trong PDF có thể được gửi sang VNPT để đọc chữ.</p>
      {error && <Alert>{error}</Alert>}
      <div>
        <Button type="submit" busy={pending}>
          {answering ? 'Gửi trả lời' : 'Gửi'}
        </Button>
      </div>
    </form>
  );
}

function FileButton({ taskId, fileId, body }: { taskId: string; fileId: string; body: string }) {
  const { pending, error, run } = useAction();
  const name = body.split('Đính kèm: ').at(-1) ?? 'file';
  const download = () => void run(async () => saveBlob(await taskApi.file(taskId, fileId), name));
  return (
    <div className="grid justify-start gap-1">
      <Button busy={pending} onClick={download}>
        Tải file đính kèm
      </Button>
      {error && <Alert>{error}</Alert>}
    </div>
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
            {m.fileId && <FileButton taskId={task.id} fileId={m.fileId} body={m.body} />}
          </li>
        ))}
      </ul>
      {(task.canWork || task.canApprove) && <MessageForm task={task} onChanged={onChanged} />}
    </div>
  );
}
