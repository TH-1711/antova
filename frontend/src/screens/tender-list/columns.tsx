import { Link } from 'react-router';
import type { Column } from '@/components/DataTable';
import type { MatchedTender, MatchView } from '@/lib/matching';
import { daysLeft, formatDateTime, formatMoney } from '@/lib/format';

const name: Column<MatchedTender> = {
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
};

const place: Column<MatchedTender>[] = [
  { key: 'investor', header: 'Chủ đầu tư', cell: (t) => t.investor },
  {
    key: 'category',
    header: 'Lĩnh vực',
    cell: (t) => (
      <>
        {t.category}
        <p className="text-muted text-sm">{t.province}</p>
      </>
    ),
  },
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

const score: Column<MatchedTender> = {
  key: 'score',
  header: 'Điểm mẫu',
  align: 'right',
  cell: (t) => t.score ?? 'Chưa chấm',
};

const reasons: Column<MatchedTender> = {
  key: 'reasons',
  header: 'Lý do loại',
  cell: (t) => (
    <ul className="text-danger text-sm">
      {t.reasons.map((r) => (
        <li key={r}>{r}</li>
      ))}
    </ul>
  ),
};

export const columnsFor = (view: MatchView) =>
  view === 'rejected' ? [name, ...place, reasons] : [name, ...place, score];
