import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { BID_STATUS } from '@/lib/bids';
import { formatDateTime } from '@/lib/format';
import { BidActions } from './BidActions';
import { useBid } from './bidOutlet';
import { LossReasons } from './LossReasons';

/** Tab Nộp & kết quả: ghi nhận đã nộp, kết quả, và lý do khi trượt. */
export function ResultTab() {
  const { row, reload } = useBid();
  const { bid } = row;
  const status = BID_STATUS[bid.status];
  return (
    <>
      <Panel title="Nộp và kết quả">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="grid gap-1">
            <Tag tone={status.tone}>{status.label}</Tag>
            <p className="text-muted">Đóng thầu {formatDateTime(bid.tender.closingAt)}</p>
          </div>
          <BidActions bid={bid} onChanged={reload} />
        </div>
      </Panel>
      {bid.status === 'LOST' && <LossReasons bid={bid} />}
    </>
  );
}
