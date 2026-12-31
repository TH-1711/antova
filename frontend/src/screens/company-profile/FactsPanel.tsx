import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { factApi, fileApi, type Fact } from '@/lib/capabilities';
import { useQuery } from '@/lib/useQuery';
import { FactForm } from './FactForm';
import { FactTable } from './FactTable';

/** Chỉ số đang mở trong form: một chỉ số có sẵn, chỉ số mới, hoặc không có. */
type Editing = Fact | 'new' | null;

const load = (signal: AbortSignal) =>
  Promise.all([factApi.list(signal), fileApi.list(signal)]).then(([facts, files]) => ({ facts, files }));

export function FactsPanel() {
  const [editing, setEditing] = useState<Editing>(null);
  const { data, error, reload } = useQuery('facts', load);
  const fact = editing === 'new' ? undefined : (editing ?? undefined);

  function finish() {
    setEditing(null);
    reload();
  }

  return (
    <>
      {editing && data && (
        <Panel title={fact ? `Sửa ${fact.name}` : 'Thêm chỉ số'}>
          <FactForm key={fact?.id ?? 'new'} fact={fact} files={data.files} onSaved={finish} onCancel={() => setEditing(null)} />
        </Panel>
      )}
      <Panel
        title="Chỉ số chấm hồ sơ"
        action={
          !editing &&
          data && (
            <Button variant="primary" onClick={() => setEditing('new')}>
              Thêm chỉ số
            </Button>
          )
        }
      >
        <p className="text-muted mb-4 max-w-prose">
          Chấm hồ sơ chỉ dùng chỉ số đã xác nhận và còn hiệu lực. Muốn xác nhận thì phải gắn minh chứng.
        </p>
        <FactList data={data} error={error} reload={reload} onEdit={setEditing} onChanged={finish} />
      </Panel>
    </>
  );
}

type ListProps = {
  data?: Awaited<ReturnType<typeof load>>;
  error?: string | null;
  reload: () => void;
  onEdit: (fact: Fact) => void;
  onChanged: () => void;
};

/** Bảng chỉ số cùng trạng thái đang tải, lỗi và chưa có gì. */
function FactList({ data, error, reload, onEdit, onChanged }: ListProps) {
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải chỉ số…
      </p>
    );
  }
  if (data.facts.length === 0) {
    return <EmptyState title="Chưa có chỉ số nào" description="Thêm chỉ số đầu tiên để chấm hồ sơ có số liệu so sánh." />;
  }
  return <FactTable rows={data.facts} onEdit={onEdit} onChanged={onChanged} />;
}
