import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { capabilityApi, factApi, type Capability, type CapabilityKind } from '@/lib/capabilities';
import { useQuery } from '@/lib/useQuery';
import { CapabilityForm } from './CapabilityForm';
import { CapabilityTable } from './CapabilityTable';
import type { KindInfo } from './kinds';

/** Mục đang mở trong form: một mục có sẵn, mục mới, hoặc không có. */
type Editing = Capability | 'new' | null;

/** Chỉ số chấm cũng là mục năng lực nhưng sửa ở mục riêng: form này không biết đơn vị và minh chứng. */
async function loadItems(kind: CapabilityKind, signal: AbortSignal) {
  const [items, facts] = await Promise.all([capabilityApi.list(kind, signal), factApi.list(signal)]);
  const factIds = new Set(facts.map((f) => f.id));
  return items.filter((item) => !factIds.has(item.id));
}

export function CapabilitiesPanel({ kind, onChanged }: { kind: KindInfo; onChanged: () => void }) {
  const [editing, setEditing] = useState<Editing>(null);
  const { data, error, reload } = useQuery(kind.value, (signal) => loadItems(kind.value, signal));

  function finish() {
    setEditing(null);
    reload();
    onChanged();
  }

  return (
    <>
      {editing && <EditPanel kind={kind} editing={editing} onSaved={finish} onCancel={() => setEditing(null)} />}
      <Panel
        title={kind.label}
        action={
          !editing && (
            <Button variant="primary" onClick={() => setEditing('new')}>
              Thêm mục
            </Button>
          )
        }
      >
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted py-12 text-center">
            Đang tải năng lực…
          </p>
        )}
        {data && <CapabilityRows kind={kind} rows={data} onEdit={setEditing} onRemoved={finish} />}
      </Panel>
    </>
  );
}

type EditProps = { kind: KindInfo; editing: Capability | 'new'; onSaved: () => void; onCancel: () => void };

function EditPanel({ kind, editing, onSaved, onCancel }: EditProps) {
  const capability = editing === 'new' ? undefined : editing;
  return (
    <Panel title={capability ? `Sửa ${capability.name}` : `Thêm vào ${kind.label}`}>
      <CapabilityForm
        key={capability?.id ?? 'new'}
        kind={kind}
        capability={capability}
        onSaved={onSaved}
        onCancel={onCancel}
      />
    </Panel>
  );
}

type RowsProps = { kind: KindInfo; rows: Capability[]; onEdit: (row: Capability) => void; onRemoved: () => void };

function CapabilityRows(props: RowsProps) {
  if (props.rows.length > 0) return <CapabilityTable {...props} />;
  return (
    <EmptyState
      title={`Chưa có mục nào trong ${props.kind.label}`}
      description="Thêm mục đầu tiên để AI có dữ liệu soạn hồ sơ."
    />
  );
}
