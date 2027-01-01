import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { GuardTag } from '@/components/GuardTag';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Extraction, Requirement } from '@/lib/api';
import { ChangedParts } from './ChangedParts';
import { ExtractionSummary } from './ExtractionSummary';
import { PreliminaryScore } from './PreliminaryScore';
import { ReadingBar } from './ReadingBar';
import { useExtraction } from './useExtraction';

const COLUMNS: Column<Requirement>[] = [
  {
    key: 'name',
    header: 'Yêu cầu',
    cell: (r) => (
      <div className="grid justify-items-start gap-1">
        <span className="font-semibold">{r.name}</span>
        {!r.guardPassed && <GuardTag />}
        {!r.guardPassed && <span className="text-muted text-sm">{r.guardReason}</span>}
      </div>
    ),
  },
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

function RequirementTable({ latest }: { latest?: Extraction }) {
  if (latest?.status !== 'DONE') return null;
  return (
    <>
      <AiModeTag mode={latest.aiMode} />
      <DataTable caption="Yêu cầu trong HSMT" columns={COLUMNS} rows={latest.requirements} rowKey={(r) => r.id} />
    </>
  );
}

export function RequirementsPanel({ tenderId }: { tenderId: string }) {
  const { latest, loaded, running, progress, failure, found, start } = useExtraction(tenderId);
  const reviewable = found.length > 0;

  return (
    <Panel
      title="Yêu cầu trong HSMT"
      action={
        <Button variant={reviewable ? 'secondary' : 'primary'} busy={running} busyLabel="AI đang đọc HSMT…" onClick={start}>
          {latest ? 'Trích lại' : 'Trích yêu cầu'}
        </Button>
      }
    >
      <div aria-live="polite" className="grid grid-cols-1 gap-3">
        {failure && <Alert>{failure}</Alert>}
        {running && <ReadingBar {...progress} />}
        {loaded && !latest && !failure && (
          <EmptyState
            title="Chưa có yêu cầu nào"
            description="AI sẽ trích từng yêu cầu kèm số trang và câu trích để bạn kiểm tra lại."
          />
        )}
        <ChangedParts latest={latest} />
        {reviewable && <ExtractionSummary tenderId={tenderId} requirements={found} />}
        <PreliminaryScore tenderId={tenderId} requirements={found} />
        <RequirementTable latest={latest} />
      </div>
    </Panel>
  );
}
