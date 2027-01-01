import { SelectField } from '@/components/SelectField';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import { METRICS, metricOf, type CapabilityKind, type Fact } from '@/lib/capabilities';

/** Sửa chỉ số thì chỉ chọn được trong cùng nhóm, máy chủ không cho đổi nhóm. */
function metricOptions(kind?: CapabilityKind) {
  const metrics = METRICS.filter((m) => !kind || m.kind === kind);
  return [{ value: '', label: 'Chọn chỉ số' }, ...metrics.map((m) => ({ value: m.field, label: m.label }))];
}

type MetricProps = {
  /** Chỉ có khi sửa: khóa danh sách chỉ số trong nhóm này. */
  kind?: CapabilityKind;
  value?: number | null;
  field: string;
  onChange: (field: string) => void;
  error?: string;
};

/** Chọn chỉ số và nhập giá trị, đơn vị theo chỉ số đã chọn. */
export function MetricFields({ kind, value, field, onChange, error }: MetricProps) {
  const metric = metricOf(field);
  const unit = metric?.unit === 'VND' ? 'đồng' : metric?.unit;
  return (
    <>
      <div className="grid gap-1.5">
        <SelectField label="Chỉ số" name="field" value={field} onChange={(e) => onChange(e.target.value)} options={metricOptions(kind)} required />
        {metric && <p className="text-muted text-sm">{metric.hint}</p>}
      </div>
      <TextField
        label={unit ? `Giá trị (${unit})` : 'Giá trị'}
        name="value"
        inputMode="numeric"
        defaultValue={value ?? ''}
        required
        error={error}
      />
    </>
  );
}

/** Tên, mô tả và hạn hiệu lực của chỉ số. */
export function DetailFields({ fact, errors }: { fact?: Pick<Fact, 'detail' | 'expiresOn'>; errors: Record<string, string> }) {
  return (
    <>
      <TextAreaField label="Mô tả" name="detail" defaultValue={fact?.detail} maxLength={1000} error={errors.detail} />
      <TextField label="Ngày hết hiệu lực" name="expiresOn" type="date" defaultValue={fact?.expiresOn ?? ''} hint="Để trống nếu không có hạn." error={errors.expiresOn} />
    </>
  );
}
