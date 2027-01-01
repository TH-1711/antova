import { Link } from 'react-router';
import { DataTable, type Column } from '@/components/DataTable';
import { Tag } from '@/components/Tag';
import { BID_STATUS, type Bid } from '@/lib/bids';
import { daysLeft, formatDateTime } from '@/lib/format';
import { StageMeter, StageNote } from './StageMeter';

const COLUMNS: Column<Bid>[] = [
  {
    key: 'tender',
    header: 'Gói thầu',
    // wrap-anywhere: chuỗi dài không có dấu cách cũng không được làm bảng tràn ngang.
    cell: ({ tender }) => (
      <div className="wrap-anywhere">
        <Link to={`/tenders/${tender.id}`} className="text-primary font-semibold hover:underline">
          {tender.name}
        </Link>
        <p className="text-muted text-sm">
          {tender.code}, {tender.investor}
        </p>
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
        <p className="text-muted text-sm">{daysLeft(tender.closingAt)}</p>
      </>
    ),
  },
  {
    key: 'status',
    header: 'Trạng thái gói',
    cell: ({ status }) => <Tag tone={BID_STATUS[status].tone}>{BID_STATUS[status].label}</Tag>,
  },
  {
    key: 'stage',
    header: 'Giai đoạn hồ sơ',
    cell: (bid) => <StageMeter bid={bid} />,
  },
  {
    key: 'open',
    header: 'Thao tác',
    cell: ({ tender }) => (
      <Link
        to={`/tenders/${tender.id}/dossier`}
        aria-label={`Mở hồ sơ: ${tender.name}`}
        className="text-primary inline-flex min-h-11 items-center font-semibold whitespace-nowrap hover:underline"
      >
        Mở hồ sơ
      </Link>
    ),
  },
];

/** "Tương tự" là ca trượt cùng lĩnh vực với gói. Không có trong bảng đếm nghĩa là chưa có ca nào. */
function radarColumn(similar: Map<string, number> | undefined): Column<Bid> {
  return {
    key: 'radar',
    header: 'Risk Radar',
    cell: ({ id, tender }) => (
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

type Props = { rows: Bid[]; similar: Map<string, number> | undefined };

export function DossierTable({ rows, similar }: Props) {
  // Cột Risk Radar đứng ngay trước cột thao tác.
  const columns = [...COLUMNS.slice(0, -1), radarColumn(similar), ...COLUMNS.slice(-1)];
  return (
    <div className="grid gap-3">
      <DataTable caption="Danh sách hồ sơ dự thầu" columns={columns} rows={rows} rowKey={(b) => b.id} />
      <StageNote />
    </div>
  );
}
