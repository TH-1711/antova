import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { DRAFT_SECTIONS } from '@/lib/approvalRules';
import type { Bid } from '@/lib/bids';
import { DocumentReview } from './DocumentReview';
import type { ApprovalData } from './useApprovalData';

export function DocumentsGate({ bid, data }: { bid: Bid; data: ApprovalData }) {
  const { runs, loaded, error } = data.drafts;

  function reload() {
    data.drafts.reload();
    data.approvals.reload();
  }

  return (
    <Panel title="Cổng 3: Duyệt từng tài liệu">
      <div aria-live="polite" className="grid gap-4">
        {error && <Alert action={<Button onClick={data.reload}>Tải lại</Button>}>{error}</Alert>}
        {!loaded && !error && (
          <p role="status" className="text-muted">
            Đang tải bản nháp…
          </p>
        )}
        {loaded &&
          DRAFT_SECTIONS.map(({ kind, title }) => (
            <DocumentReview
              key={kind}
              title={title}
              drafts={runs.filter((d) => d.kind === kind)}
              bidId={bid.id}
              locked={bid.dossierLocked}
              onReviewed={reload}
            />
          ))}
      </div>
    </Panel>
  );
}
