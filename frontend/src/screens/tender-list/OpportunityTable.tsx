import { Link } from 'react-router';
import { DataTable, type Column } from '@/components/DataTable';
import { DeadlineTag } from '@/components/DeadlineTag';
import { GoNoGoButtons } from '@/components/GoNoGoButtons';
import { InterestToggle } from '@/components/InterestToggle';
import { PreferenceNote } from '@/components/PreferenceNote';
import { Tag } from '@/components/Tag';
import type { Extraction } from '@/lib/api';
import { BID_STATUS } from '@/lib/bids';
import { formatDateTime, formatMoney } from '@/lib/format';
import type { MatchView } from '@/lib/matching';
import type { Opportunity } from '@/lib/opportunities';

/** Chỉ nói điều đã biết từ lần trích yêu cầu. Đạt hay chưa đạt xem trong báo cáo. */
function Assessment({ id, run }: { id: string; run?: Extraction }) {
  const to = `/tenders/${id}/assessment`;
  if (run?.status === 'PENDING') return <Tag tone="info">Đang đánh giá</Tag>;
  if (run?.status === 'FAILED') return <Tag tone="danger">Đánh giá lỗi</Tag>;
  if (!run) {
    return (
      <Link to={to} className="text-muted hover:text-primary hover:underline">
        Chưa đánh giá
      </Link>
    );
  }
  const fatal = run.requirements.filter((r) => r.severity === 'Gây loại').length;
  const unread = run.requirements.filter((r) => !r.confirmed).length;
  return (
    <div>
      <Link to={to} className="text-primary font-semibold hover:underline">
        {run.requirements.length} tiêu chí đã trích
      </Link>
      {fatal > 0 && <p className="text-danger text-xs">{fatal} điều kiện có nguy cơ bị loại</p>}
      {unread > 0 && <p className="text-warning text-xs">{unread} chờ xác nhận</p>}
    </div>
  );
}

function Decision({ row: { tender, bid }, onChanged }: { row: Opportunity; onChanged: () => void }) {
  if (!bid || bid.status === 'SAVED') return <GoNoGoButtons tender={tender} bid={bid} onChanged={onChanged} />;
  return (
    <Link to={`/bids/${bid.id}`} className="text-primary font-semibold hover:underline">
      {bid.status === 'PREPARING' ? 'Đang tham gia' : BID_STATUS[bid.status].label}
    </Link>
  );
}

const COLUMNS: Column<Opportunity>[] = [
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
        <PreferenceNote preference={t.preference} />
      </>
    ),
  },
  { key: 'price', header: 'Giá trị', align: 'right', cell: ({ tender }) => formatMoney(tender.estimatedPrice) },
  {
    key: 'closing',
    header: 'Hạn đóng',
    cell: ({ tender }) => (
      <>
        <DeadlineTag closingAt={tender.closingAt} />
        <span className="text-muted block text-xs">{formatDateTime(tender.closingAt)}</span>
      </>
    ),
  },
  { key: 'assessment', header: 'Đánh giá AI', cell: (o) => <Assessment id={o.tender.id} run={o.run} /> },
];

const interest = (onChanged: () => void): Column<Opportunity> => ({
  key: 'interest',
  header: 'Quan tâm',
  cell: ({ tender, bid }) => (
    <InterestToggle tenderId={tender.id} tenderName={tender.name} bid={bid} onChanged={onChanged} />
  ),
});

const decision = (onChanged: () => void): Column<Opportunity> => ({
  key: 'decision',
  header: 'Quyết định',
  cell: (o) => <Decision row={o} onChanged={onChanged} />,
});

const score: Column<Opportunity> = {
  key: 'score',
  header: 'Điểm mẫu',
  align: 'right',
  cell: ({ tender }) => tender.score ?? 'Chưa chấm',
};

const reasons: Column<Opportunity> = {
  key: 'reasons',
  header: 'Lý do loại',
  cell: ({ tender }) => (
    <ul className="text-danger text-sm">
      {tender.reasons?.map((r) => (
        <li key={r}>{r}</li>
      ))}
    </ul>
  ),
};

/** Gói bị loại chỉ nói lý do. Danh sách chờ quyết định không có điểm. */
function columnsFor(onChanged: () => void, view?: MatchView) {
  if (view === 'rejected') return [...COLUMNS.filter((c) => c.key !== 'assessment'), reasons];
  const columns = [...COLUMNS, decision(onChanged), interest(onChanged)];
  if (view === 'matched') return columns.flatMap((c) => (c.key === 'price' ? [c, score] : [c]));
  return columns;
}

type Props = { rows: readonly Opportunity[]; view?: MatchView; onChanged: () => void };

export function OpportunityTable({ rows, view, onChanged }: Props) {
  const columns = columnsFor(onChanged, view);
  return <DataTable caption="Cơ hội đấu thầu" columns={columns} rows={rows} rowKey={(o) => o.tender.id} />;
}
