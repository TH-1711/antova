import { ActionLink } from '@/components/ActionLink';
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
import { nextStepOf } from '@/lib/nextStep';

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

function Next({ row }: { row: Execution }) {
  const { text, action } = nextStepOf(row);
  return (
    <div className="max-w-full md:max-w-32">
      {action ? (
        <ActionLink to={action.to} tip={text}>
          {action.label}
        </ActionLink>
      ) : (
        <span className="text-muted block truncate">{text}</span>
      )}
    </div>
  );
}

const COLUMNS: Column<Execution>[] = [
  {
    key: 'name',
    header: 'Gói thầu',
    cell: ({ bid }) => (
      <div className="max-w-full md:max-w-36">
        <Link to={`/bids/${bid.id}`} className="hover:text-primary block truncate font-semibold hover:underline">
          {bid.tender.name}
        </Link>
        <span className="text-muted block truncate text-xs">{bid.tender.code}</span>
        <span className="text-muted block text-xs tabular-nums">{formatMoney(bid.tender.estimatedPrice)}</span>
      </div>
    ),
  },
  {
    key: 'status',
    align: 'center',
    header: 'Trạng thái',
    cell: ({ bid }) => <Tag tone={BID_STATUS[bid.status].tone}>{BID_STATUS[bid.status].label}</Tag>,
  },
  { key: 'stage', align: 'center', header: 'Giai đoạn hồ sơ', cell: ({ bid }) => <StageMeter bid={bid} /> },
  { key: 'dossier', align: 'center', header: 'Bản nháp AI', cell: (r) => <Drafts row={r} /> },
  { key: 'closing', align: 'center', header: 'Đóng thầu', cell: (r) => <Closing row={r} /> },
  {
    key: 'next',
    header: 'Việc tiếp theo',
    cell: (row) => <Next row={row} />,
  },
];

/** "Tương tự" là ca trượt cùng lĩnh vực với gói. Không có trong bảng đếm nghĩa là chưa có ca nào. */
function radarColumn(similar: Map<string, number> | undefined): Column<Execution> {
  return {
    key: 'radar',
    align: 'center',
    header: 'Radar Rủi Ro',
    cell: ({ bid: { id, tender } }) => (
      <ActionLink to={`/risk-radar?bid=${id}`} icon="radar" label={`Xem rủi ro của gói: ${tender.name}`}>
        {similar ? `${similar.get(tender.category) ?? 0} ca tương tự` : 'Xem rủi ro'}
      </ActionLink>
    ),
  };
}

type Props = { rows: readonly Execution[]; similar: Map<string, number> | undefined };

export function PortfolioTable({ rows, similar }: Props) {
  // Cột Radar Rủi Ro đứng ngay trước cột thao tác.
  const columns = [...COLUMNS.slice(0, -1), radarColumn(similar), ...COLUMNS.slice(-1)];
  return (
    <div className="grid gap-3">
      <DataTable caption="Gói đang dự thầu" columns={columns} rows={rows} rowKey={(r) => r.bid.id} />
      <StageNote />
    </div>
  );
}
