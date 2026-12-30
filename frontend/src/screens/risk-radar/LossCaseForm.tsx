import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { SelectField } from '@/components/SelectField';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import { CATEGORIES } from '@/lib/categories';
import { riskApi } from '@/lib/risks';
import { useSubmit } from '@/lib/useSubmit';

export function LossCaseForm({ onSaved, onCancel }: { onSaved: () => void; onCancel: () => void }) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await riskApi.createLossCase({
      title: String(form.get('title')),
      category: String(form.get('category')),
      reason: String(form.get('reason')),
      lesson: String(form.get('lesson')),
    });
    onSaved();
  });

  return (
    <form onSubmit={onSubmit} className="grid gap-4">
      {error && <Alert>{error}</Alert>}
      <TextField label="Tên ca trượt" name="title" maxLength={200} required autoFocus error={fields.title} />
      <SelectField label="Lĩnh vực" name="category" options={CATEGORIES} />
      <TextAreaField label="Lý do trượt" name="reason" maxLength={1000} required error={fields.reason} />
      <TextAreaField label="Bài học rút ra" name="lesson" maxLength={1000} required error={fields.lesson} />
      <div className="flex flex-wrap gap-3">
        <Button type="submit" busy={pending} busyLabel="Đang lưu…">
          Lưu ca trượt
        </Button>
        <Button onClick={onCancel}>Bỏ thay đổi</Button>
      </div>
    </form>
  );
}
