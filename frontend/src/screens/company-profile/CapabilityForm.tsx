import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import { ApiError } from '@/lib/api';
import { capabilityApi, type Capability, type CapabilityInput } from '@/lib/capabilities';
import { useSubmit } from '@/lib/useSubmit';
import type { KindInfo } from './kinds';

type Props = {
  kind: KindInfo;
  /** Trống khi thêm mới. */
  capability?: Capability;
  onSaved: () => void;
  onCancel: () => void;
};

/** Cho phép gõ 1.200.000 hay 1 200 000. Giới hạn 15 chữ số vì số lớn hơn bị làm tròn trong trình duyệt. */
function readAmount(raw: string): number | null {
  const digits = raw.replace(/[.\s]/g, '');
  if (!digits) return null;
  if (!/^\d{1,15}$/.test(digits)) {
    const message = 'Nhập số tiền là số nguyên, tối đa 15 chữ số.';
    throw new ApiError('validation_error', 'Thông tin nhập chưa hợp lệ.', { amount: message });
  }
  return Number(digits);
}

function readForm(form: FormData): CapabilityInput {
  const text = (name: string) => String(form.get(name) ?? '').trim();
  return {
    name: text('name'),
    detail: text('detail'),
    amount: readAmount(text('amount')),
    expiresOn: text('expiresOn') || null,
  };
}

export function CapabilityForm({ kind, capability, onSaved, onCancel }: Props) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    const body = readForm(form);
    await (capability ? capabilityApi.update(capability.id, body) : capabilityApi.create(kind.value, body));
    onSaved();
  });

  return (
    <form onSubmit={onSubmit} className="grid gap-4">
      {error && <Alert>{error}</Alert>}
      <TextField label={kind.nameLabel} name="name" defaultValue={capability?.name} maxLength={200} required autoFocus error={fields.name} />
      <TextAreaField label="Mô tả" name="detail" defaultValue={capability?.detail} maxLength={1000} hint={kind.detailHint} error={fields.detail} />
      {kind.amountLabel && (
        <TextField
          label={kind.amountLabel}
          name="amount"
          inputMode="numeric"
          defaultValue={capability?.amount ?? ''}
          error={fields.amount}
        />
      )}
      {kind.expiresLabel && (
        <TextField label={kind.expiresLabel} name="expiresOn" type="date" defaultValue={capability?.expiresOn ?? ''} error={fields.expiresOn} />
      )}
      <div className="flex flex-wrap gap-3">
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang lưu…">
          Lưu mục
        </Button>
        <Button onClick={onCancel}>Bỏ thay đổi</Button>
      </div>
    </form>
  );
}
