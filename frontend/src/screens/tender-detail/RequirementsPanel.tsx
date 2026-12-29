import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { api, type Requirement } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';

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
  const [starting, setStarting] = useState(false);
  const [startError, setStartError] = useState('');
  const { data, error, reload } = useQuery(
    tenderId,
    (signal) => api.extractions(tenderId, signal),
    (list) => list[0]?.status === 'PENDING',
  );
  const latest = data?.[0];
  const running = starting || latest?.status === 'PENDING';

  async function start() {
    setStarting(true);
    setStartError('');
    try {
      await api.requestExtraction(tenderId);
      reload();
    } catch (e) {
      setStartError(e instanceof Error ? e.message : 'Chưa gửi được yêu cầu. Vui lòng thử lại.');
    } finally {
      setStarting(false);
    }
  }

  const failure =
    startError ||
    error ||
    (latest?.status === 'FAILED' && !starting ? 'AI chưa trích được yêu cầu. Kiểm tra dịch vụ AI rồi chạy lại.' : '');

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
        {data && !latest && !failure && (
          <EmptyState
            title="Chưa có yêu cầu nào"
            description="AI sẽ trích từng yêu cầu kèm số trang và câu trích để bạn kiểm tra lại."
          />
        )}
        {latest?.status === 'DONE' && (
          <DataTable caption="Yêu cầu trong HSMT" columns={COLUMNS} rows={latest.requirements} rowKey={(r) => r.id} />
        )}
      </div>
    </Panel>
  );
}
