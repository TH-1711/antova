import { Link, useSearchParams } from 'react-router';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import type { Bid } from '@/lib/bids';
import { daysLeft, isClosed } from '@/lib/format';
import { awaitingDecision, companyBids } from '@/lib/opportunities';
import { useQuery } from '@/lib/useQuery';
import { MatchNotice } from './MatchNotice';
import { SampleGuide } from './SampleGuide';
import { useTenderFilters } from './useTenderFilters';
import { DecisionView, DiscoveryView, useMarket } from './views';

type StatsProps = { matched?: number; waiting: Bid[] };

/** Ba con số gọn, chỉ về việc chọn gói. Việc đang làm hồ sơ nằm bên Quản lý dự thầu. */
function Stats({ matched, waiting }: StatsProps) {
  const soonest = waiting.find((b) => !isClosed(b.tender.closingAt));
  const items = [
    { label: 'Gói phù hợp', value: matched ?? '…', to: '/tenders' },
    { label: 'Chờ quyết định', value: waiting.length, to: '/tenders?view=decide' },
    {
      label: 'Hạn gần nhất đang chờ',
      value: soonest ? daysLeft(soonest.tender.closingAt) : '—',
      to: soonest ? `/tenders/${soonest.tender.id}/assessment` : '/tenders?view=decide',
    },
  ];
  return (
    <ul className="grid gap-3 sm:grid-cols-3">
      {items.map((s) => (
        <li key={s.label}>
          <Link
            to={s.to}
            className="rounded-panel border-line bg-surface hover:border-primary flex items-baseline gap-3 border px-4 py-2"
          >
            <span className="text-2xl font-semibold tabular-nums">{s.value}</span>
            <span className="text-muted">{s.label}</span>
          </Link>
        </li>
      ))}
    </ul>
  );
}

export function TenderListScreen() {
  const controls = useTenderFilters();
  const { filters, linkTo } = controls;
  const [params] = useSearchParams();
  const deciding = params.get('view') === 'decide';
  const market = useMarket(filters);
  const bids = useQuery('tender-tabs', companyBids);
  const waiting = awaitingDecision(bids.data ?? []);
  const counts = market.data?.counts;
  const count = (n?: number) => (n === undefined ? '' : ` (${n})`);
  const on = (view: string) => !deciding && filters.view === view;
  return (
    <>
      <PageHeader
        title="Thông tin thầu"
        description="Gói hợp khẩu vị xếp theo điểm, cùng điểm thì gói đóng sớm ở trên."
        action={<LinkButton to="/taste-profile">Sửa khẩu vị</LinkButton>}
      />
      <SampleGuide bids={bids} />
      {market.data && !deciding && <MatchNotice hasProfile={market.data.hasProfile} />}
      <Stats matched={counts?.matched} waiting={waiting} />
      <TabLinks
        label="Nhóm gói thầu"
        tabs={[
          { to: linkTo('matched'), label: `Phù hợp${count(counts?.matched)}`, active: on('matched') },
          { to: linkTo('rejected'), label: `Bị loại${count(counts?.rejected)}`, active: on('rejected') },
          { to: '/tenders?view=decide', label: `Chờ quyết định (${waiting.length})`, active: deciding },
        ]}
      />
      {deciding ? <DecisionView /> : <DiscoveryView {...controls} market={market} />}
    </>
  );
}
