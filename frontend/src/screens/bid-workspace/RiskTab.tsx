import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { ScanResult } from '@/components/ScanResult';
import { riskApi } from '@/lib/risks';
import { useRuns } from '@/lib/useRuns';
import { useBid } from './bidOutlet';

/** Tab Rủi ro: lần quét mới nhất đã xong của gói. */
export function RiskTab() {
  const { bid } = useBid().row;
  const runs = useRuns(bid.id, (signal) => riskApi.scans(bid.id, signal));
  const done = runs.runs.find((r) => r.status === 'DONE');
  const scan = () => void runs.start(() => riskApi.requestScan(bid.id));
  if (!runs.loaded) return runs.error ? <Alert>{runs.error}</Alert> : <p role="status">Đang tải cảnh báo…</p>;
  return (
    <Panel title="Cảnh báo từ Radar">
      {runs.error && <Alert>{runs.error}</Alert>}
      <div className="flex flex-wrap gap-2">
        <Button variant="primary" busy={runs.running} busyLabel="Đang quét…" onClick={scan}>
          Quét rủi ro
        </Button>
        <LinkButton to={`/risk-radar?bid=${bid.id}`}>Mở Radar của gói</LinkButton>
      </div>
      {done ? <ScanResult scan={done} tenderId={bid.tender.id} /> : <EmptyState title="Gói này chưa được quét" />}
    </Panel>
  );
}
