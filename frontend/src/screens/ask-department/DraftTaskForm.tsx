import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import type { Consultation } from '@/lib/consultations';
import { taskApi } from '@/lib/tasks';
import { useSubmit } from '@/lib/useSubmit';

/** Soạn task từ câu vừa hỏi. Task chỉ là đề xuất, trưởng phòng mình duyệt gửi mới tới phòng kia. */
export function DraftTaskForm({ item, bidId }: { item: Consultation; bidId: string }) {
  const [open, setOpen] = useState(false);
  const [sent, setSent] = useState(false);
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await taskApi.create({
      bidId,
      departmentId: item.departmentId,
      parentId: null,
      title: String(form.get('title') ?? ''),
      detail: String(form.get('detail') ?? ''),
      deadline: null,
    });
    setSent(true);
  });

  if (sent) {
    return (
      <p role="status" className="text-success font-semibold">
        Đã đề xuất task, chờ duyệt gửi ở AI Hub.
      </p>
    );
  }
  if (!open) {
    return (
      <div>
        <Button onClick={() => setOpen(true)}>Soạn task từ câu này</Button>
      </div>
    );
  }
  return (
    <form onSubmit={(e) => void onSubmit(e)} className="border-line grid gap-3 border-t pt-3">
      <TextField
        label="Tên task"
        name="title"
        required
        maxLength={200}
        defaultValue={item.question.slice(0, 200)}
        error={fields.title}
      />
      <TextAreaField
        label="Việc cần làm"
        name="detail"
        required
        maxLength={4000}
        defaultValue={`Từ câu hỏi: ${item.question}`}
        error={fields.detail}
      />
      {error && <Alert>{error}</Alert>}
      <div className="flex flex-wrap gap-2">
        <Button type="submit" busy={pending}>
          Đề xuất task
        </Button>
        <Button onClick={() => setOpen(false)}>Đóng</Button>
      </div>
    </form>
  );
}
