import { Link } from 'react-router';
import { Button } from '@/components/Button';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { Pagination } from '@/components/Pagination';
import type { Page, Tender } from '@/lib/api';
import { daysLeft, formatDateTime, formatMoney } from '@/lib/format';

const COLUMNS: Column<Tender>[] = [
  {
    key: 'name',
    header: 'Gói thầu',
    cell: (t) => (
      <>
        <Link to={`/tenders/${t.id}`} className="text-primary font-semibold hover:underline">
          {t.name}
        </Link>
        <p className="text-muted text-sm">{t.code}</p>
      </>
    ),
  },
  { key: 'investor', header: 'Chủ đầu tư', cell: (t) => t.investor },
  { key: 'category', header: 'Lĩnh vực', cell: (t) => t.category },
  { key: 'price', header: 'Giá gói', align: 'right', cell: (t) => formatMoney(t.estimatedPrice) },
  {
    key: 'closing',
    header: 'Đóng thầu',
    align: 'right',
    cell: (t) => (
      <>
        {formatDateTime(t.closingAt)}
        <p className="text-muted text-sm">{daysLeft(t.closingAt)}</p>
      </>
    ),
  },
];

type Props = {
  result: Page<Tender>;
  /** Đang tải bộ lọc mới: giữ bảng cũ và làm mờ. */
  loading: boolean;
  isFiltered: boolean;
  onPage: (page: number) => void;
  onClear: () => void;
};

export function TenderResults({ result: { data, meta }, loading, isFiltered, onPage, onClear }: Props) {
  if (data.length === 0) {
    return (
      <EmptyState
        title="Không có gói thầu phù hợp"
        action={isFiltered && <Button onClick={onClear}>Xóa bộ lọc</Button>}
      />
    );
  }
  return (
    <div aria-busy={loading} className="aria-busy:opacity-60">
      <DataTable caption="Danh sách gói thầu" columns={COLUMNS} rows={data} rowKey={(t) => t.id} />
      <Pagination page={meta.page} totalPages={meta.totalPages} onChange={onPage} />
    </div>
  );
}
