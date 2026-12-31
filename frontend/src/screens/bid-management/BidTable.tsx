import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { DataTable, type Column } from '@/components/DataTable';
import { Monogram } from '@/components/Monogram';
import { Tag } from '@/components/Tag';
import { BID_STATUS, type Bid } from '@/lib/bids';
import { daysLeft, formatDateTime, isClosed } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { BidActions } from './BidActions';

const COLUMNS: Column<Bid>[] = [
  {
    key: 'tender',
    header: 'Gói thầu',
    cell: ({ tender }) => (
      <div className="flex items-start gap-3">
        <Monogram text={tender.category} />
        <div className="min-w-0 wrap-break-word">
          <Link to={`/tenders/${tender.id}`} className="hover:text-primary font-semibold hover:underline">
            {tender.name}
          </Link>
          <p className="text-muted text-sm">{tender.investor}</p>
          <p className="text-muted text-sm">
            {tender.code} · {tender.category}
          </p>
        </div>
      </div>
    ),
  },
  {
    key: 'closing',
    header: 'Đóng thầu',
    align: 'right',
    cell: ({ tender }) => (
      <>
        {formatDateTime(tender.closingAt)}
        <div className="mt-1">
          <Tag tone={isClosed(tender.closingAt) ? 'neutral' : 'open'}>{daysLeft(tender.closingAt)}</Tag>
        </div>
      </>
    ),
  },
  {
    key: 'status',
    header: 'Trạng thái',
    cell: ({ status }) => <Tag tone={BID_STATUS[status].tone}>{BID_STATUS[status].label}</Tag>,
  },
  {
    key: 'work',
    header: 'Làm hồ sơ',
    cell: ({ id }) => (
      <ul className="grid">
        {[
          { to: `/ai-hub?bid=${id}`, label: 'Soạn hồ sơ' },
          { to: `/risk-radar?bid=${id}`, label: 'Quét rủi ro' },
          { to: `/tovabot?bid=${id}`, label: 'Hỏi TovaBot' },
        ].map((link) => (
          <li key={link.label}>
            <Link to={link.to} className="text-primary inline-flex min-h-11 items-center whitespace-nowrap hover:underline">
              {link.label}
            </Link>
          </li>
        ))}
      </ul>
    ),
  },
];

export function BidTable({ rows, onChanged }: { rows: Bid[]; onChanged: () => void }) {
  const { pending, error, run } = useAction();

  async function change(action: () => Promise<unknown>) {
    if (await run(action)) onChanged();
  }

  const columns = [
    ...COLUMNS,
    {
      key: 'actions',
      header: 'Thao tác',
      cell: (bid: Bid) => <BidActions bid={bid} busy={pending} onChange={(action) => void change(action)} />,
    },
  ];
  return (
    <div className="grid gap-3">
      {error && <Alert>{error}</Alert>}
      <DataTable caption="Gói đang dự thầu" columns={columns} rows={rows} rowKey={(b) => b.id} />
    </div>
  );
}
