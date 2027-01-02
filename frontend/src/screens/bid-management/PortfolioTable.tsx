import { Link } from 'react-router';
import { DossierProgress } from '@/components/DossierProgress';
import { DataTable, type Column } from '@/components/DataTable';
import { DeadlineTag } from '@/components/DeadlineTag';
import { StageMeter, StageNote } from '@/components/StageMeter';
import { Tag } from '@/components/Tag';
import { BID_STATUS } from '@/lib/bids';
import { formatDateTime, formatMoney } from '@/lib/format';
import type { Execution } from '@/lib/bidStage';
import { hubLink, stuckOf } from '@/lib/hubs';

/** Đã nộp hay đã có kết quả thì không đếm ngược nữa. */
function Closing({ row: { bid } }: { row: Execution }) {
  if (bid.status === 'PREPARING') return <DeadlineTag closingAt={bid.tender.closingAt} />;
  return <span className="text-muted">{formatDateTime(bid.tender.closingAt)}</span>;
}

/** Số mục đã duyệt, kèm số task đang kẹt ở AI Hub. */
function Drafts({ row }: { row: Execution }) {
  const blocked = stuckOf(row);
  return (
    <>
      <DossierProgress row={row} />
      {blocked > 0 && (
        <Link to={hubLink(row.bid.id)} className="text-danger mt-1 block text-xs font-semibold hover:underline">
          {blocked} task đang kẹt
        </Link>
      )}
    </>
  );
}

const COLUMNS: Column<Execution>[] = [
  {
    key: 'name',
    header: 'Gói thầu',
    cell: ({ bid }) => (
      <>
        <Link to={`/bids/${bid.id}`} className="hover:text-primary font-semibold hover:underline">
          {bid.tender.name}
        </Link>
        <span className="text-muted block text-xs">
          {bid.tender.code} · {formatMoney(bid.tender.estimatedPrice)}
        </span>
      </>
    ),
  },
  {
    key: 'status',
    header: 'Trạng thái',
    cell: ({ bid }) => <Tag tone={BID_STATUS[bid.status].tone}>{BID_STATUS[bid.status].label}</Tag>,
  },
  { key: 'stage', header: 'Giai đoạn hồ sơ', cell: ({ bid }) => <StageMeter bid={bid} /> },
  { key: 'dossier', header: 'Bản nháp AI', cell: (r) => <Drafts row={r} /> },
  { key: 'closing', header: 'Đóng thầu', cell: (r) => <Closing row={r} /> },
  {
    key: 'open',
    header: 'Thao tác',
    cell: ({ bid }) => (
      <Link
        to={`/tenders/${bid.tender.id}/dossier`}
        aria-label={`Mở hồ sơ: ${bid.tender.name}`}
        className="text-primary inline-flex min-h-11 items-center font-semibold whitespace-nowrap hover:underline"
      >
        Mở hồ sơ
      </Link>
    ),
  },
];

/** "Tương tự" là ca trượt cùng lĩnh vực với gói. Không có trong bảng đếm nghĩa là chưa có ca nào. */
function radarColumn(similar: Map<string, number> | undefined): Column<Execution> {
  return {
    key: 'radar',
    header: 'Risk Radar',
    cell: ({ bid: { id, tender } }) => (
      <Link
        to={`/risk-radar?bid=${id}`}
        aria-label={`Xem rủi ro của gói: ${tender.name}`}
        className="text-primary inline-flex min-h-11 items-center font-semibold whitespace-nowrap hover:underline"
      >
        {similar ? `${similar.get(tender.category) ?? 0} ca tương tự` : 'Xem rủi ro'}
      </Link>
    ),
  };
}

type Props = { rows: readonly Execution[]; similar: Map<string, number> | undefined };

export function PortfolioTable({ rows, similar }: Props) {
  // Cột Risk Radar đứng ngay trước cột thao tác.
  const columns = [...COLUMNS.slice(0, -1), radarColumn(similar), ...COLUMNS.slice(-1)];
  return (
    <div className="grid gap-3">
      <DataTable caption="Gói đang dự thầu" columns={columns} rows={rows} rowKey={(r) => r.bid.id} />
      <StageNote />
    </div>
  );
}
