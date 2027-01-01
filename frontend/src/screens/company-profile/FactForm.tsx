import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextField } from '@/components/TextField';
import { ApiError } from '@/lib/api';
import { factApi, metricOf, type CapabilityFile, type Fact, type FactInput } from '@/lib/capabilities';
import { useSubmit } from '@/lib/useSubmit';
import { EvidenceFields, readEvidence } from './EvidenceFields';
import { DetailFields, MetricFields } from './FactFields';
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

type Props = {
  /** Trống khi thêm mới. */
  fact?: Fact;
  /** Giá trị điền sẵn cho chỉ số mới, như đề xuất trích từ file. */
  draft?: FactInput;
  files: CapabilityFile[];
  onSaved: () => void;
  onCancel: () => void;
};

export function FactForm({ fact, draft, files, onSaved, onCancel }: Props) {
  const initial = fact ?? draft;
  const [field, setField] = useState<string>(() => metricOf(initial?.field ?? '')?.field ?? '');
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    const body = readFact(form, fact);
    await (fact ? factApi.replace(fact.id, body) : factApi.create(body));
    onSaved();
  });

  return (
    <form onSubmit={onSubmit} className="grid gap-4">
      {error && <Alert>{error}</Alert>}
      {fact?.confirmed && <p className="text-warning text-sm">Lưu thay đổi thì phải xác nhận lại chỉ số này.</p>}
      <MetricFields kind={fact?.kind} value={initial?.value} field={field} onChange={setField} error={fields.value} />
      <TextField label="Tên gợi nhớ" name="name" defaultValue={initial?.name} maxLength={200} required hint="Ví dụ tên hợp đồng hoặc năm báo cáo." error={fields.name} />
      <DetailFields fact={initial} errors={fields} />
      <EvidenceFields files={files} initial={initial?.evidence ?? []} />
      <div className="flex flex-wrap gap-3">
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang lưu…">
          Lưu chỉ số
        </Button>
        <Button onClick={onCancel}>Bỏ thay đổi</Button>
      </div>
    </form>
  );
}
