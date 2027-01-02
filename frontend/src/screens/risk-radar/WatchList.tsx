import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { DataTable, type Column } from '@/components/DataTable';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { Bid } from '@/lib/bids';
import { formatDateTime } from '@/lib/format';
import { companyBids } from '@/lib/opportunities';
import { riskApi, type RiskScan, type RiskWarning } from '@/lib/risks';
import { useQuery } from '@/lib/useQuery';

type Row = { bid: Bid; last?: RiskScan; done?: RiskScan };

const LEVELS: readonly { key: RiskWarning['severity']; label: string; tone: 'danger' | 'warning' | 'neutral' }[] = [
  { key: 'HIGH', label: 'Cao', tone: 'danger' },
  { key: 'MEDIUM', label: 'Trung bình', tone: 'warning' },
  { key: 'LOW', label: 'Thấp', tone: 'neutral' },
];

function Highest({ scan }: { scan?: RiskScan }) {
  const level = LEVELS.find((l) => scan?.warnings.some((w) => w.severity === l.key));
  return level ? <Tag tone={level.tone}>{level.label}</Tag> : <span className="text-muted">—</span>;
}

function stateOf({ last, done }: Row) {
  if (!last) return <Tag tone="neutral">Chưa quét</Tag>;
  if (last.status === 'PENDING') return <Tag tone="info">Đang quét</Tag>;
  if (last.status === 'FAILED') return <Tag tone="danger">Quét lỗi</Tag>;
  return <Tag tone={done ? 'success' : 'neutral'}>Đã quét</Tag>;
}

const COLUMNS: Column<Row>[] = [
  {
    key: 'name',
    header: 'Gói thầu',
    cell: ({ bid }) => (
      <>
        <Link to={`/risk-radar?bid=${bid.id}`} className="hover:text-primary font-semibold hover:underline">
          {bid.tender.name}
        </Link>
        <span className="text-muted block text-xs">{bid.tender.code}</span>
      </>
    ),
  },
  {
    key: 'at',
    align: 'center',
    header: 'Lần quét gần nhất',
    cell: ({ done }) => (done ? formatDateTime(done.createdAt) : '—'),
  },
  { key: 'count', header: 'Số cảnh báo', cell: ({ done }) => done?.warnings.length ?? '—', align: 'count' },
  { key: 'level', align: 'center', header: 'Mức cao nhất', cell: ({ done }) => <Highest scan={done} /> },
  { key: 'state', align: 'center', header: 'Trạng thái quét', cell: stateOf },
];

async function load(signal: AbortSignal): Promise<Row[]> {
  const bids = (await companyBids(signal)).filter((b) => b.status === 'PREPARING');
  return Promise.all(
    bids.map(async (bid) => {
      const scans = await riskApi.scans(bid.id, signal);
      return { bid, last: scans[0], done: scans.find((s) => s.status === 'DONE') };
    }),
  );
}

/** Các gói đang soạn và kết quả quét mới nhất của từng gói. */
export function WatchList() {
  const { data, error } = useQuery('radar-watch', load);
  if (error) return <Alert>{error}</Alert>;
  if (!data) return <p role="status">Đang tải các gói đang theo dõi…</p>;
  return (
    <Panel title="Gói đang theo dõi">
      {data.length === 0 ? (
        <EmptyState
          title="Chưa có gói nào đang soạn"
          action={<LinkButton to="/tenders">Xem Thông tin thầu</LinkButton>}
        />
      ) : (
        <DataTable caption="Gói đang theo dõi" columns={COLUMNS} rows={data} rowKey={(r) => r.bid.id} />
      )}
    </Panel>
  );
}
