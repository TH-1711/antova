import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { DeadlineTag } from '@/components/DeadlineTag';
import { EmptyState } from '@/components/EmptyState';
import { GoNoGoButtons } from '@/components/GoNoGoButtons';
import { InterestToggle } from '@/components/InterestToggle';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import type { Bid } from '@/lib/bids';
import { formatDateTime, formatMoney } from '@/lib/format';

const columnsFor = (onChanged: () => void): Column<Bid>[] => [
  {
    key: 'name',
    header: 'Gói thầu',
    cell: ({ tender: t }) => (
      <>
        <Link to={`/tenders/${t.id}`} className="hover:text-primary font-semibold hover:underline">
          {t.name}
        </Link>
        <span className="text-muted block text-xs">
          {t.code} · {t.investor} · {t.province}
        </span>
      </>
    ),
  },
  { key: 'price', header: 'Giá trị', align: 'right', cell: ({ tender }) => formatMoney(tender.estimatedPrice) },
  {
    key: 'closing',
    align: 'center',
    header: 'Hạn đóng',
    cell: ({ tender }) => (
      <>
        <DeadlineTag closingAt={tender.closingAt} />
        <span className="text-muted block text-xs">{formatDateTime(tender.closingAt)}</span>
      </>
    ),
  },
  {
    key: 'decision',
    align: 'center',
    header: 'Quyết định',
    cell: (bid) => <GoNoGoButtons tender={bid.tender} bid={bid} onChanged={onChanged} />,
  },
  {
    key: 'interest',
    align: 'center',
    header: 'Quan tâm',
    cell: (bid) => (
      <InterestToggle tenderId={bid.tender.id} tenderName={bid.tender.name} bid={bid} onChanged={onChanged} />
    ),
  },
];

type Props = { bids?: readonly Bid[]; error?: string; onChanged: () => void };

/** Gói đang quan tâm, chưa GO hay NO GO. */
export function InterestList({ bids, error, onChanged }: Props) {
  return (
    <Panel>
      {error && <Alert action={<Button onClick={onChanged}>Tải lại</Button>}>{error}</Alert>}
      {!bids && !error && (
        <p role="status" className="text-muted py-12 text-center">
          Đang tải gói quan tâm…
        </p>
      )}
      {bids && bids.length === 0 && (
        <EmptyState
          title="Chưa có gói nào được quan tâm"
          description="Bấm ngôi sao ở danh sách gói thầu để lưu vào đây."
          action={<LinkButton to="/tenders">Xem gói thầu</LinkButton>}
        />
      )}
      {bids && bids.length > 0 && (
        <DataTable caption="Gói đang quan tâm" columns={columnsFor(onChanged)} rows={bids} rowKey={(b) => b.id} />
      )}
    </Panel>
  );
}
