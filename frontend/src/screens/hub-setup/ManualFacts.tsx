import type { FormEvent } from 'react';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { TextField } from '@/components/TextField';
import type { CapabilityKind } from '@/lib/capabilities';
import { FACT_KINDS, type HubFact } from '@/lib/hubSend';

type Props = { items: HubFact[]; onAdd: (fact: HubFact) => void; onRemove: (index: number) => void };

const KINDS = Object.entries(FACT_KINDS).map(([value, label]) => ({ value, label }));

function read(form: FormData): HubFact {
  const amount = String(form.get('amount') ?? '');
  return {
    capabilityId: null,
    kind: form.get('kind') as CapabilityKind,
    name: String(form.get('name')).trim(),
    detail: '',
    amount: amount ? Number(amount) : null,
    expiresOn: null,
  };
}

/** Số chỉ dùng cho gói này, không ghi vào kho năng lực. */
export function ManualFacts({ items, onAdd, onRemove }: Props) {
  const submit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const fact = read(new FormData(event.currentTarget));
    if (!fact.name) return;
    onAdd(fact);
    event.currentTarget.reset();
  };
  return (
    <Panel title="Số nhập tay cho gói này">
      <ul className="divide-line mb-3 grid divide-y">
        {items.map((f, index) => (
          <li key={`${f.name}-${index}`} className="flex flex-wrap items-center gap-3 py-2">
            <span className="min-w-0 flex-1 wrap-break-word">
              <span className="font-semibold">{f.name}</span>
              <span className="text-muted"> · {FACT_KINDS[f.kind]}</span>
              {f.amount !== null && <span className="text-muted"> · {f.amount.toLocaleString('vi-VN')}</span>}
            </span>
            <Button aria-label={`Bỏ ${f.name}`} onClick={() => onRemove(index)}>
              Bỏ
            </Button>
          </li>
        ))}
      </ul>
      <form onSubmit={submit} className="grid items-end gap-3 md:grid-cols-[12rem_minmax(0,1fr)_12rem_auto]">
        <SelectField label="Loại" name="kind" options={KINDS} />
        <TextField label="Tên" name="name" maxLength={200} required />
        <TextField label="Giá trị (số)" name="amount" type="number" min={0} step={1} />
        <Button type="submit">Thêm</Button>
      </form>
    </Panel>
  );
}
