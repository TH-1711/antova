import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { awaitingDecision, companyBids } from '@/lib/opportunities';
import { useQuery } from '@/lib/useQuery';
import { EarlyAlertsView } from './EarlyAlertsView';
import { MatchNotice } from './MatchNotice';
import { SampleGuide } from './SampleGuide';
import { TasteDialog } from './TasteDialog';
import { useTasteDialog } from './useTasteDialog';
import { useTenderFilters } from './useTenderFilters';
import { DecisionView, DiscoveryView, useMarket } from './views';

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
        {
          to: linkTo('matched'),
          icon: 'list',
          label: `Thị trường đang mở${count(counts?.matched)}`,
          active: view === 'matched',
        },
        {
          to: '/tenders?view=decide',
          icon: 'clock',
          label: `Đang tìm hiểu${count(waiting)}`,
          active: view === 'decide',
        },
        {
          to: linkTo('rejected'),
          icon: 'x',
          label: `Không tham gia${count(counts?.rejected)}`,
          active: view === 'rejected',
        },
        { to: '/tenders?view=early', icon: 'bell', label: 'Báo sớm', active: view === 'early' },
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

/** Tab có thanh tìm thì nút Khẩu vị nằm trong thanh đó, tab khác thì nằm ở đầu trang. */
function Header({ early, tasteTo }: { early: boolean; tasteTo?: string }) {
  return (
    <PageHeader
      title="Thông tin thầu"
      description={
        early
          ? 'Gói sắp mời thầu theo kế hoạch, hợp khẩu vị công ty.'
          : 'Gói hợp khẩu vị xếp theo điểm, cùng điểm thì gói đóng sớm ở trên.'
      }
      action={tasteTo && <LinkButton to={tasteTo}>Sửa khẩu vị</LinkButton>}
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
      <Header early={view === 'early'} tasteTo={listing ? undefined : taste.to} />
      <SampleGuide bids={bids} />
      {market.data && listing && <MatchNotice hasProfile={market.data.hasProfile} />}
      <GroupTabs view={view} linkTo={controls.linkTo} counts={counts} waiting={waiting.length} />
      {listing && <DiscoveryView {...controls} market={market} onChanged={decided} tasteTo={taste.to} />}
      {view === 'decide' && <DecisionView onChanged={decided} />}
      {view === 'early' && <EarlyAlertsView version={version} />}
      {taste.isOpen && <TasteDialog onClose={() => taste.close()} onSaved={saved} onUnlearned={refresh} />}
    </>
  );
}
