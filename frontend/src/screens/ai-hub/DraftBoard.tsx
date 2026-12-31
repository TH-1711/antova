import { useState } from 'react';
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
  // Mục vừa bấm. Lỗi hiện ngay trong mục đó, vì bản nháp dài đẩy đầu trang ra khỏi màn hình.
  const [requested, setRequested] = useState<DraftKind>();

  function write(kind: DraftKind) {
    setRequested(kind);
    void start(() => aiHubApi.requestDraft(bidId, kind));
  }

  return (
    <>
      {error && !(loaded && requested) && <Alert>{error}</Alert>}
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
            error={kind === requested ? error : ''}
            onWrite={() => write(kind)}
            onReviewed={reload}
          />
        ))}
    </>
  );
}
