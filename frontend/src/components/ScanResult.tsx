import { AiModeTag } from '@/components/AiModeTag';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { Tag } from '@/components/Tag';
import { formatDateTime } from '@/lib/format';
import type { RiskScan, RiskWarning } from '@/lib/risks';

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

/** Kết quả một lần quét rủi ro. Ghi giờ quét, vì HSMT và bản nháp có thể đã đổi sau đó. */
export function ScanResult({ scan }: { scan: RiskScan }) {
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
