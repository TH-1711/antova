import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import type { Agent } from '@/lib/agentApi';
import { taskApi, type Task } from '@/lib/tasks';
import { useSubmit } from '@/lib/useSubmit';

type Props = { bidId: string; agents: Agent[]; onCreated: (task: Task) => void; onClose: () => void };

/** Hạn nhập theo ngày, tính đến hết ngày đó giờ máy người dùng. */
const endOfDay = (date: string) => (date ? new Date(`${date}T23:59:59`).toISOString() : null);

/** Tạo xong task nằm ở "Chờ duyệt gửi", người giao duyệt thì phòng nhận mới thấy việc chạy. */
export function NewTaskForm({ bidId, agents, onCreated, onClose }: Props) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    const text = (name: string) => String(form.get(name) ?? '');
    const task = await taskApi.create({
      bidId,
      departmentId: text('departmentId'),
      parentId: null,
      title: text('title'),
      detail: text('detail'),
      deadline: endOfDay(text('deadline')),
    });
    onCreated(task);
  });
  const options = agents
    .filter((a) => a.departmentActive)
    .map((a) => ({ value: a.departmentId, label: a.departmentName }));

  return (
    <Panel title="Giao task mới">
      <form onSubmit={(e) => void onSubmit(e)} className="grid gap-3">
        <div className="grid gap-3 sm:grid-cols-2">
          <SelectField label="Phòng nhận" name="departmentId" options={options} />
          <TextField
            label="Hạn"
            name="deadline"
            type="date"
            min={new Date().toLocaleDateString('en-CA', { timeZone: 'Asia/Ho_Chi_Minh' })}
          />
        </div>
        <TextField label="Tên task" name="title" required maxLength={200} error={fields.title} />
        <TextAreaField label="Việc cần làm" name="detail" required maxLength={4000} error={fields.detail} />
        {error && <Alert>{error}</Alert>}
        <div className="flex flex-wrap gap-2">
          <Button type="submit" variant="primary" busy={pending}>
            Tạo task
          </Button>
          <Button onClick={onClose}>Đóng</Button>
        </div>
      </form>
    </Panel>
  );
}
