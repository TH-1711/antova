import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { api, latestDone } from '@/lib/api';
import { useQuery } from '@/lib/useQuery';
import { RequiredList } from './RequiredList';

/** Những gì gói thầu đang đòi, để người dùng biết cần chọn giấy tờ nào. */
export function RequiredPanel({ tenderId }: { tenderId: string }) {
  const { data, error, reload } = useQuery(
    tenderId,
    (signal) => api.extractions(tenderId, signal),
    (list) => list[0]?.status === 'PENDING',
  );
  const found = latestDone(data ?? [])?.requirements ?? [];
  const confirmed = found.filter((r) => r.confirmed).length;

  return (
    <Panel title={confirmed > 0 ? `HSMT yêu cầu ${confirmed} mục` : 'Yêu cầu của gói này'} icon="list">
      <div className="grid grid-cols-1 gap-3">
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted">
            Đang tải yêu cầu…
          </p>
        )}
        {data && <RequiredList tenderId={tenderId} found={found} newest={data[0]} />}
      </div>
    </Panel>
  );
}
