import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { formatDateTime } from '@/lib/format';
import { riskApi, type RiskScan, type RiskWarning } from '@/lib/risks';
import { useRuns } from '@/lib/useRuns';

const SEVERITIES = {
  HIGH: { label: 'Cao', tone: 'danger' },
  MEDIUM: { label: 'Trung bình', tone: 'warning' },
  LOW: { label: 'Thấp', tone: 'neutral' },
} as const;

const COLUMNS: Column<RiskWarning>[] = [
  {
    key: 'severity',
    header: 'Mức độ',
    cell: (w) => <Tag tone={SEVERITIES[w.severity].tone}>{SEVERITIES[w.severity].label}</Tag>,
  },
  {
    key: 'title',
    header: 'Cảnh báo',
    cell: (w) => (
      <>
        <span className="font-semibold">{w.title}</span>
        <p>{w.detail}</p>
      </>
    ),
  },
  { key: 'case', header: 'Ca trượt cũ', cell: (w) => w.lossCaseTitle },
  {
    key: 'source',
    header: 'Căn cứ',
    cell: (w) => (
      <>
        Trang {w.page}
        <p className="text-muted text-sm">“{w.quote}”</p>
      </>
    ),
  },
];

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
        <DataTable caption="Cảnh báo rủi ro" columns={COLUMNS} rows={scan.warnings} rowKey={(w) => w.id} />
      )}
    </div>
  );
}

/** Đang tải, chưa quét lần nào, hoặc lần quét mới nhất bị lỗi. */
function ScanStatus({ loaded, latest }: { loaded: boolean; latest?: { status: string; failureReason?: string | null } }) {
  if (!loaded) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải kết quả quét…
      </p>
    );
  }
  if (!latest) {
    return <EmptyState title="Chưa quét lần nào" description="Mỗi cảnh báo sẽ kèm ca trượt cũ và câu trích trong HSMT." />;
  }
  if (latest.status !== 'FAILED') return null;
  return <Alert>{latest.failureReason ?? 'AI chưa quét được. Kiểm tra dịch vụ AI rồi chạy lại.'}</Alert>;
}

export function ScanPanel({ bidId }: { bidId: string }) {
  const { runs, loaded, running, error, start } = useRuns(bidId, (signal) => riskApi.scans(bidId, signal));
  const latest = runs[0];
  const ready = runs.find((s) => s.status === 'DONE');

  return (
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
        {!error && <ScanStatus loaded={loaded} latest={latest} />}
        {ready && <ScanResult scan={ready} />}
      </div>
    </Panel>
  );
}
