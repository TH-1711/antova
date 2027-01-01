import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { formatDateTime } from '@/lib/format';
import { riskApi, type RiskScan } from '@/lib/risks';
import { useRuns } from '@/lib/useRuns';
import { RiskCards } from './RiskCards';
import { RiskSummary } from './RiskSummary';

function ScanResult({ scan }: { scan: RiskScan }) {
  return (
    <div className="grid gap-3">
      <AiModeTag mode={scan.aiMode} />
      <p className="text-muted text-sm">Quét lúc {formatDateTime(scan.createdAt)}</p>
      {scan.warnings.length === 0 ? (
        <EmptyState
          title="Không thấy điểm trùng với ca trượt cũ"
          description="Kết quả này chỉ dựa trên các ca đã có. Bạn vẫn cần tự kiểm tra hồ sơ trước khi nộp."
        />
      ) : (
        <RiskCards warnings={scan.warnings} />
      )}
    </div>
  );
}

export function ScanPanel({ bidId }: { bidId: string }) {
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
          {ready && <ScanResult scan={ready} />}
        </div>
      </Panel>
    </>
  );
}
