import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { SelectField } from '@/components/SelectField';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import { ApiError } from '@/lib/api';
import { METRICS, factApi, metricOf, type CapabilityFile, type Fact, type FactInput } from '@/lib/capabilities';
import { useSubmit } from '@/lib/useSubmit';
import { EvidenceFields, readEvidence } from './EvidenceFields';
import { readNumber } from './readNumber';

function readFact(form: FormData, fact?: Fact): FactInput {
  const text = (name: string) => String(form.get(name) ?? '').trim();
  const metric = metricOf(text('field'));
  if (!metric) throw new ApiError('validation_error', 'Chọn chỉ số.');
  const value = readNumber(text('value'), 'value', metric.unit === 'VND');
  if (value === null) throw new ApiError('validation_error', 'Nhập giá trị.', { value: 'Nhập giá trị.' });
  return {
    kind: metric.kind,
    field: metric.field,
    unit: metric.unit,
    value,
    name: text('name'),
    detail: text('detail'),
    expiresOn: text('expiresOn') || null,
    evidence: readEvidence(form),
    // PUT thay toàn bộ, nên gửi lại giấy tờ còn thiếu đã có.
    missingDocs: fact?.missingDocs ?? [],
  };
}

/** Sửa chỉ số thì chỉ chọn được trong cùng nhóm, máy chủ không cho đổi nhóm. */
function metricOptions(fact?: Fact) {
  const metrics = METRICS.filter((m) => !fact || m.kind === fact.kind);
  return [{ value: '', label: 'Chọn chỉ số' }, ...metrics.map((m) => ({ value: m.field, label: m.label }))];
}

type Props = {
  /** Trống khi thêm mới. */
  fact?: Fact;
  files: CapabilityFile[];
  onSaved: () => void;
  onCancel: () => void;
};

export function FactForm({ fact, files, onSaved, onCancel }: Props) {
  const [field, setField] = useState<string>(() => metricOf(fact?.field ?? '')?.field ?? '');
  const metric = metricOf(field);
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    const body = readFact(form, fact);
    await (fact ? factApi.replace(fact.id, body) : factApi.create(body));
    onSaved();
  });

  return (
    <form onSubmit={onSubmit} className="grid gap-4">
      {error && <Alert>{error}</Alert>}
      {fact?.confirmed && <p className="text-warning text-sm">Lưu thay đổi thì phải xác nhận lại chỉ số này.</p>}
      <div className="grid gap-1.5">
        <SelectField label="Chỉ số" name="field" value={field} onChange={(e) => setField(e.target.value)} options={metricOptions(fact)} required />
        {metric && <p className="text-muted text-sm">{metric.hint}</p>}
      </div>
      <TextField label="Tên gợi nhớ" name="name" defaultValue={fact?.name} maxLength={200} required hint="Ví dụ tên hợp đồng hoặc năm báo cáo." error={fields.name} />
      <TextField
        label={metric ? `Giá trị (${metric.unit === 'VND' ? 'đồng' : metric.unit})` : 'Giá trị'}
        name="value"
        inputMode="numeric"
        defaultValue={fact?.value ?? ''}
        required
        error={fields.value}
      />
      <TextAreaField label="Mô tả" name="detail" defaultValue={fact?.detail} maxLength={1000} error={fields.detail} />
      <TextField label="Ngày hết hiệu lực" name="expiresOn" type="date" defaultValue={fact?.expiresOn ?? ''} hint="Để trống nếu không có hạn." error={fields.expiresOn} />
      <EvidenceFields files={files} initial={fact?.evidence ?? []} />
      <div className="flex flex-wrap gap-3">
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang lưu…">
          Lưu chỉ số
        </Button>
        <Button onClick={onCancel}>Bỏ thay đổi</Button>
      </div>
    </form>
  );
}
