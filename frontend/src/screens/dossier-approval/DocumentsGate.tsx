import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import type { Bid } from '@/lib/bids';
import { draftsOf, sectionsFor } from '@/lib/dossierGates';
import { DocumentReview } from './DocumentReview';
import type { ApprovalData } from './useApprovalData';

export function DocumentsGate({ bid, data }: { bid: Bid; data: ApprovalData }) {
  const review = data.review.data;
  const error = data.reviewError;

  return (
    <Panel title="Cổng 3: Duyệt từng tài liệu">
      <div aria-live="polite" className="grid gap-4">
        {error && <Alert action={<Button onClick={data.reload}>Tải lại</Button>}>{error}</Alert>}
        {!review && !error && (
          <p role="status" className="text-muted">
            Đang tải bản nháp…
          </p>
        )}
        {review &&
          sectionsFor(review.drafts, review.items).map((section) => (
            <DocumentReview
              key={section.itemId ?? section.kind}
              title={section.title}
              drafts={draftsOf(review.drafts, section)}
              approvals={review.approvals}
              bidId={bid.id}
              locked={bid.lockReason === 'LOCKED'}
              onReviewed={data.reload}
            />
          ))}
      </div>
    </Panel>
  );
}
