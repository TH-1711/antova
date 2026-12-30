import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Requirement } from '@/lib/api';
import { useExtraction } from './useExtraction';

const COLUMNS: Column<Requirement>[] = [
  { key: 'name', header: 'Yêu cầu', cell: (r) => <span className="font-semibold">{r.name}</span> },
  { key: 'condition', header: 'Điều kiện', cell: (r) => r.condition },
  {
    key: 'source',
    header: 'Căn cứ',
    cell: (r) => (
      <>
        Trang {r.page}
        <p className="text-muted text-sm">“{r.quote}”</p>
      </>
    ),
  },
  { key: 'severity', header: 'Hậu quả', cell: (r) => <Tag tone="danger">{r.severity}</Tag> },
];

export function RequirementsPanel({ tenderId }: { tenderId: string }) {
  const { latest, loaded, running, failure, start } = useExtraction(tenderId);

  return (
    <Panel
      title="Yêu cầu trong HSMT"
      action={
        <Button variant="primary" busy={running} busyLabel="AI đang đọc HSMT…" onClick={start}>
          {latest ? 'Trích lại' : 'Trích yêu cầu'}
        </Button>
      }
    >
      <div aria-live="polite">
        {failure && <Alert>{failure}</Alert>}
        {loaded && !latest && !failure && (
          <EmptyState
            title="Chưa có yêu cầu nào"
            description="AI sẽ trích từng yêu cầu kèm số trang và câu trích để bạn kiểm tra lại."
          />
        )}
        {latest?.status === 'DONE' && (
          <div className="grid gap-3">
            <AiModeTag mode={latest.aiMode} />
            <DataTable caption="Yêu cầu trong HSMT" columns={COLUMNS} rows={latest.requirements} rowKey={(r) => r.id} />
          </div>
        )}
      </div>
    </Panel>
  );
}
