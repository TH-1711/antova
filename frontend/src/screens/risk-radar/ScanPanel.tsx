import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { riskApi } from '@/lib/risks';
import { useRuns } from '@/lib/useRuns';
import { RiskSummary } from './RiskSummary';
import { ScanDetail } from './ScanDetail';

export function ScanPanel({ bidId, tenderId }: { bidId: string; tenderId: string }) {
  const { runs, loaded, running, error, start } = useRuns(bidId, (signal) => riskApi.scans(bidId, signal));
  const latest = runs[0];
  const ready = runs.find((s) => s.status === 'DONE');

  return (
    <>
      <RiskSummary scan={ready} />
      <Panel
        title="Cảnh báo rủi ro"
        action={
          <Button
            variant="primary"
            busy={running}
            busyLabel="AI đang quét…"
            onClick={() => void start(() => riskApi.requestScan(bidId))}
          >
            {latest ? 'Quét lại' : 'Quét rủi ro'}
          </Button>
        }
      >
        <div aria-live="polite" className="grid gap-4">
          {error && <Alert>{error}</Alert>}
          {!error && latest?.status === 'FAILED' && (
            <Alert>{latest.failureReason ?? 'AI chưa quét được. Kiểm tra dịch vụ AI rồi chạy lại.'}</Alert>
          )}
          {loaded && !latest && !error && (
            <EmptyState
              title="Chưa quét lần nào"
              description="Mỗi cảnh báo sẽ kèm ca trượt cũ và câu trích trong HSMT."
            />
          )}
          {ready && <ScanDetail key={ready.id} scanId={ready.id} tenderId={tenderId} />}
        </div>
      </Panel>
    </>
  );
}
