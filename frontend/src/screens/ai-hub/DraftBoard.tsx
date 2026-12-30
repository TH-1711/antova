import { Alert } from '@/components/Alert';
import { aiHubApi, type DraftKind } from '@/lib/aiHub';
import { useRuns } from '@/lib/useRuns';
import { DraftSection } from './DraftSection';

const SECTIONS: readonly { kind: DraftKind; title: string }[] = [
  { kind: 'COVER_LETTER', title: 'Đơn dự thầu' },
  { kind: 'CAPABILITY', title: 'Năng lực và kinh nghiệm' },
  { kind: 'TECHNICAL', title: 'Đề xuất kỹ thuật' },
];

export function DraftBoard({ bidId }: { bidId: string }) {
  const { runs, loaded, running, error, start, reload } = useRuns(bidId, (signal) => aiHubApi.drafts(bidId, signal));

  return (
    <>
      {error && <Alert>{error}</Alert>}
      {!loaded && !error && (
        <p role="status" className="text-muted py-12 text-center">
          Đang tải bản nháp…
        </p>
      )}
      {loaded &&
        SECTIONS.map(({ kind, title }) => (
          <DraftSection
            key={kind}
            title={title}
            drafts={runs.filter((d) => d.kind === kind)}
            locked={running}
            onWrite={() => void start(() => aiHubApi.requestDraft(bidId, kind))}
            onReviewed={reload}
          />
        ))}
    </>
  );
}
