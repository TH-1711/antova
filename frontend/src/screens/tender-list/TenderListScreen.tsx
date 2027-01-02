import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import type { Bid } from '@/lib/bids';
import { daysLeft, isClosed } from '@/lib/format';
import { awaitingDecision, companyBids } from '@/lib/opportunities';
import { useQuery } from '@/lib/useQuery';
import { EarlyAlertsView } from './EarlyAlertsView';
import { MatchNotice } from './MatchNotice';
import { SampleGuide } from './SampleGuide';
import { TasteDialog } from './TasteDialog';
import { useTasteDialog } from './useTasteDialog';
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

type GroupProps = {
  view: string;
  linkTo: ReturnType<typeof useTenderFilters>['linkTo'];
  counts?: { matched: number; rejected: number };
  waiting: number;
};

function GroupTabs({ view, linkTo, counts, waiting }: GroupProps) {
  const count = (n?: number) => (n === undefined ? '' : ` (${n})`);
  return (
    <TabLinks
      label="Nhóm gói thầu"
      tabs={[
        { to: linkTo('matched'), label: `Phù hợp${count(counts?.matched)}`, active: view === 'matched' },
        { to: linkTo('rejected'), label: `Bị loại${count(counts?.rejected)}`, active: view === 'rejected' },
        { to: '/tenders?view=decide', label: `Chờ quyết định${count(waiting)}`, active: view === 'decide' },
        { to: '/tenders?view=early', label: 'Báo sớm', active: view === 'early' },
      ]}
    />
  );
}

/** Tab đang mở: hai danh sách gói lấy từ bộ lọc, hai tab còn lại đọc thẳng trên URL. */
function useTab(listView: string) {
  const [params] = useSearchParams();
  const requested = params.get('view');
  return requested === 'decide' || requested === 'early' ? requested : listView;
}

function Header({ early, tasteTo }: { early: boolean; tasteTo: string }) {
  return (
    <PageHeader
      title="Thông tin thầu"
      description={
        early
          ? 'Gói sắp mời thầu theo kế hoạch, hợp khẩu vị công ty.'
          : 'Gói hợp khẩu vị xếp theo điểm, cùng điểm thì gói đóng sớm ở trên.'
      }
      action={<LinkButton to={tasteTo}>Sửa khẩu vị</LinkButton>}
    />
  );
}

export function TenderListScreen() {
  const controls = useTenderFilters();
  const view = useTab(controls.filters.view);
  const listing = view === 'matched' || view === 'rejected';
  const taste = useTasteDialog();
  // Tăng sau mỗi lần lưu khẩu vị hay xóa một điều đã học, để danh sách và báo sớm tải lại.
  const [version, setVersion] = useState(0);
  const market = useMarket(controls.filters, version);
  const bids = useQuery('tender-tabs', companyBids);
  const waiting = awaitingDecision(bids.data ?? []);
  const counts = market.data?.counts;
  const refresh = () => setVersion((n) => n + 1);
  const saved = () => {
    refresh();
    taste.close(true);
  };
  const decided = () => {
    bids.reload();
    market.reload();
  };
  return (
    <>
      <Header early={view === 'early'} tasteTo={taste.to} />
      <SampleGuide bids={bids} />
      {market.data && listing && <MatchNotice hasProfile={market.data.hasProfile} />}
      <Stats matched={counts?.matched} waiting={waiting} />
      <GroupTabs view={view} linkTo={controls.linkTo} counts={counts} waiting={waiting.length} />
      {listing && <DiscoveryView {...controls} market={market} onChanged={decided} />}
      {view === 'decide' && <DecisionView onChanged={decided} />}
      {view === 'early' && <EarlyAlertsView version={version} />}
      {taste.isOpen && <TasteDialog onClose={() => taste.close()} onSaved={saved} onUnlearned={refresh} />}
    </>
  );
}
