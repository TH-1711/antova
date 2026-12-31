import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { SelectField } from '@/components/SelectField';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import { api, type Requirement } from '@/lib/api';
import { REQUIREMENT_FIELD_OPTIONS } from '@/lib/requirementFields';
import { useSubmit } from '@/lib/useSubmit';
import { useMounted } from './useMounted';

type Props = {
  requirement: Requirement;
  onSaved: (next: Requirement) => void;
  onClose: () => void;
};

/** Sửa tại chỗ. Ô không kiểm soát, nên lưu lỗi vẫn giữ chữ đang gõ. */
export function RequirementForm({ requirement, onSaved, onClose }: Props) {
  const mounted = useMounted();
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    const body = {
      name: String(form.get('name')),
      condition: String(form.get('condition')),
      field: String(form.get('field')),
    };
    onSaved(await api.reviewRequirement(requirement.id, body));
    // Đã sang sửa mục khác trong lúc chờ thì không đóng form đang mở.
    if (mounted.current) onClose();
  });

  return (
    <form className="grid gap-3" onSubmit={onSubmit}>
      {error && <Alert>{error}</Alert>}
      <TextField label="Tên yêu cầu" name="name" defaultValue={requirement.name.replace(/\s*[\r\n]+\s*/g, ' ')} error={fields.name} autoFocus />
      <TextAreaField label="Điều kiện" name="condition" defaultValue={requirement.condition} error={fields.condition} />
      <SelectField
        label="Loại yêu cầu"
        name="field"
        options={REQUIREMENT_FIELD_OPTIONS}
        defaultValue={requirement.field ?? ''}
        hint="Không khớp loại nào thì chọn Chưa phân loại."
        error={fields.field}
      />
      <div className="flex flex-wrap gap-3">
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang lưu…">
          Lưu
        </Button>
        <Button disabled={pending} onClick={onClose}>
          Bỏ thay đổi
        </Button>
      </div>
    </form>
  );
}
