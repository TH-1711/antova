import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { SelectField } from '@/components/SelectField';
import { TextField } from '@/components/TextField';
import { OPERATORS, REQUIREMENT_GROUPS, TEMPLATE_METRICS, type TemplateContent } from '@/lib/templates';
import { useSubmit } from '@/lib/useSubmit';

const KINDS = [
  { value: 'metric', label: 'So một chỉ số năng lực' },
  { value: 'group', label: 'Nhắc cả một nhóm yêu cầu' },
];

function ConditionFields({ initial }: { initial?: TemplateContent }) {
  const [kind, setKind] = useState(initial?.requirementGroup ? 'group' : 'metric');
  return (
    <>
      <SelectField label="Cách kiểm" options={KINDS} value={kind} onChange={(e) => setKind(e.target.value)} />
      {kind === 'metric' ? (
        <div className="grid gap-4 md:grid-cols-2">
          <SelectField label="Chỉ số" name="metric" options={TEMPLATE_METRICS} defaultValue={initial?.metric ?? undefined} />
          <SelectField label="Phép so sánh" name="op" options={OPERATORS} defaultValue={initial?.op ?? undefined} />
        </div>
      ) : (
        <div className="grid gap-1.5">
          <SelectField
            label="Nhóm yêu cầu"
            name="requirementGroup"
            options={REQUIREMENT_GROUPS}
            defaultValue={initial?.requirementGroup ?? undefined}
          />
          <p className="text-muted text-sm">
            Mẫu theo nhóm không so số. Mọi yêu cầu đã xác nhận trong nhóm được báo “chưa rõ” để bạn tự kiểm tra.
          </p>
        </div>
      )}
    </>
  );
}

/** Ô không hiện trên form thì gửi null, đúng kiểu "một trong hai" của máy chủ. */
function readContent(form: FormData): TemplateContent {
  const value = (name: string) => (form.get(name) as string | null) ?? null;
  return {
    title: value('title') ?? '',
    metric: value('metric'),
    requirementGroup: value('requirementGroup'),
    op: value('op') as TemplateContent['op'],
  };
}

type Props = {
  initial?: TemplateContent;
  onSave: (content: TemplateContent) => Promise<unknown>;
  onSaved: () => void;
  onCancel: () => void;
};

export function TemplateForm({ initial, onSave, onSaved, onCancel }: Props) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await onSave(readContent(form));
    onSaved();
  });

  return (
    <form onSubmit={onSubmit} className="grid gap-4">
      {error && <Alert>{error}</Alert>}
      <TextField
        label="Tên mẫu"
        name="title"
        maxLength={200}
        required
        autoFocus
        defaultValue={initial?.title}
        error={fields.title}
      />
      <ConditionFields initial={initial} />
      <div className="flex flex-wrap gap-3">
        <Button type="submit" busy={pending} busyLabel="Đang lưu…">
          Lưu bản nháp
        </Button>
        <Button onClick={onCancel}>Bỏ thay đổi</Button>
      </div>
    </form>
  );
}
