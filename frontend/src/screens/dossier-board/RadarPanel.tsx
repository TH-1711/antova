import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { ScanResult } from '@/components/ScanResult';
import { riskApi, type RiskScan } from '@/lib/risks';
import { useQuery } from '@/lib/useQuery';
import { hubLink } from '@/lib/hubs';

/** Cảnh báo của lần quét gần nhất, để thấy ngay khi làm hồ sơ. Quét và quét lại nằm ở Radar Rủi Ro. */
export function RadarPanel({ bidId }: { bidId: string }) {
  const { data, error, reload } = useQuery(
    `scans|${bidId}`,
    (signal) => riskApi.scans(bidId, signal),
    (list) => list[0]?.status === 'PENDING',
  );

  return (
    <Panel title="Cảnh báo rủi ro">
      <div aria-live="polite" className="grid gap-4">
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {!data && !error && (
          <p role="status" className="text-muted">
            Đang tải cảnh báo…
          </p>
        )}
        {data && <Latest scans={data} />}
        <div className="flex flex-wrap gap-3">
          <LinkButton to={`/risk-radar?bid=${bidId}`}>Mở Radar Rủi Ro</LinkButton>
          <LinkButton to={hubLink(bidId)}>Mở AI Hub</LinkButton>
        </div>
      </div>
    </Panel>
  );
}

function Latest({ scans }: { scans: RiskScan[] }) {
  const newest = scans[0];
  if (!newest) {
    return <EmptyState title="Chưa quét lần nào" description="Mở Radar Rủi Ro để so hồ sơ với các ca trượt cũ." />;
  }
  const done = scans.find((scan) => scan.status === 'DONE');
  return (
    <>
      {newest.status === 'PENDING' && (
        <p role="status" className="text-muted">
          AI đang quét…
        </p>
      )}
      {newest.status === 'FAILED' && <Alert>{newest.failureReason ?? 'Lần quét gần nhất bị lỗi.'}</Alert>}
      {done && <ScanResult scan={done} />}
    </>
  );
}
