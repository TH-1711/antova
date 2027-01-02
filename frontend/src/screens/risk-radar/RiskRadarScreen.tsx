import { useSearchParams } from 'react-router';
import { BidPicker } from '@/components/BidPicker';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { RouteSteps, type RouteStep } from '@/components/RouteSteps';
import { TabLinks } from '@/components/TabLinks';
import { useBidChoice } from '@/lib/useBidChoice';
import { LossCasesPanel } from './LossCasesPanel';
import { NewsPanel } from './NewsPanel';
import { ScanPanel } from './ScanPanel';
import { TemplateAlerts } from './TemplateAlerts';
import { TemplatesPanel } from './TemplatesPanel';
import { hubLink } from '@/lib/hubs';

const HOW: readonly RouteStep[] = [
  { title: '1. Ghi ca trượt cũ ở Kho ca trượt', note: 'Lý do trượt và bài học', icon: 'book', state: 'todo' },
  { title: '2. Chọn gói rồi bấm Quét', note: 'AI đối chiếu HSMT với các ca cũ', icon: 'radar', state: 'current' },
  { title: '3. Sửa điểm trùng trước khi nộp', note: 'Mỗi cảnh báo kèm số trang', icon: 'pen', state: 'todo' },
];

function ScanTab() {
  const choice = useBidChoice();
  return (
    <BidPicker {...choice}>
      {(bid) => (
        <>
          <div>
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
      <RouteSteps label="Cách Radar làm việc" steps={HOW} />
      <TabLinks
        label="Phần của Radar"
        tabs={[
          { to: tabLink(params, null), label: 'Cảnh báo', active: !cases && !templates },
          { to: tabLink(params, 'cases'), label: 'Kho ca trượt', active: cases },
          { to: tabLink(params, 'templates'), label: 'Mẫu kiểm', active: templates },
        ]}
      />
      {templates ? <TemplatesPanel /> : cases ? <LossCasesPanel /> : <ScanTab />}
    </>
  );
}
