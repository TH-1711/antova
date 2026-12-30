import { PageHeader } from '@/components/PageHeader';
import type { Tender } from '@/lib/api';
import { closingIn } from '@/lib/format';
import { BidAction } from './BidAction';

export function TenderHeader({ tender }: { tender: Tender }) {
  return (
    <PageHeader
      code={tender.code}
      title={tender.name}
      action={
        <div className="grid gap-2 sm:justify-items-end">
          <p className="text-warning font-semibold">{closingIn(tender.closingAt)}</p>
          <BidAction tenderId={tender.id} />
        </div>
      }
    />
  );
}
