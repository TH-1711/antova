import { useSearchParams } from 'react-router';
import { BidPicker } from '@/components/BidPicker';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { TabLinks } from '@/components/TabLinks';
import { useBidChoice } from '@/lib/useBidChoice';
import { LossCasesPanel } from './LossCasesPanel';
import { NewsPanel } from './NewsPanel';
import { WatchList } from './WatchList';
import { ScanPanel } from './ScanPanel';
import { TemplateAlerts } from './TemplateAlerts';
import { TemplatesPanel } from './TemplatesPanel';
import { hubLink } from '@/lib/hubs';

function ScanTab() {
  const choice = useBidChoice();
  const [params] = useSearchParams();
  if (!params.get('bid')) return <WatchList />;
  return (
    <BidPicker {...choice}>
      {(bid) => (
        <>
          <div className="flex flex-wrap gap-2">
            <LinkButton to="/risk-radar">Các gói đang theo dõi</LinkButton>
            <LinkButton to={hubLink(bid.id)}>Soạn hồ sơ ở AI Hub</LinkButton>
          </div>
          <ScanPanel key={bid.id} bidId={bid.id} tenderId={bid.tender.id} />
          <TemplateAlerts key={`templates-${bid.id}`} bidId={bid.id} tenderId={bid.tender.id} />
          <NewsPanel key={`news-${bid.id}`} bidId={bid.id} />
        </>
      )}
    </BidPicker>
  );
}

/** Tab nằm ở ?tab=, đổi tab thì giữ nguyên các tham số khác như ?bid=. */
function tabLink(params: URLSearchParams, tab: 'cases' | 'templates' | null) {
  const next = new URLSearchParams(params);
  if (tab) next.set('tab', tab);
  else next.delete('tab');
  const search = next.toString();
  return search ? `/risk-radar?${search}` : '/risk-radar';
}

export function RiskRadarScreen() {
  const [params] = useSearchParams();
  const tab = params.get('tab');
  const cases = tab === 'cases';
  const templates = tab === 'templates';
  return (
    <>
      <PageHeader title="Radar Rủi Ro" description="Lấy lỗi của các lần trượt cũ để soi hồ sơ đang soạn." />
      <TabLinks
        label="Phần của Radar"
        tabs={[
          { to: tabLink(params, null), label: 'Gói đang theo dõi', icon: 'radar', active: !cases && !templates },
          { to: tabLink(params, 'cases'), label: 'Kho ca trượt', icon: 'database', active: cases },
          { to: tabLink(params, 'templates'), label: 'Mẫu kiểm', icon: 'clipboard', active: templates },
        ]}
      />
      {templates ? <TemplatesPanel /> : cases ? <LossCasesPanel /> : <ScanTab />}
    </>
  );
}
