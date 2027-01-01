import { BidPicker } from '@/components/BidPicker';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { RouteSteps, type RouteStep } from '@/components/RouteSteps';
import { useBidChoice } from '@/lib/useBidChoice';
import { LossCasesPanel } from './LossCasesPanel';
import { ScanPanel } from './ScanPanel';

const HOW: readonly RouteStep[] = [
  { title: '1. Ghi ca trượt cũ (cuối trang)', note: 'Lý do trượt và bài học', icon: 'book', state: 'todo' },
  { title: '2. Chọn gói rồi bấm Quét', note: 'AI đối chiếu HSMT với các ca cũ', icon: 'radar', state: 'current' },
  { title: '3. Sửa điểm trùng trước khi nộp', note: 'Mỗi cảnh báo kèm số trang', icon: 'pen', state: 'todo' },
];

export function RiskRadarScreen() {
  const choice = useBidChoice();
  return (
    <>
      <PageHeader title="Radar Rủi Ro" description="Lấy lỗi của các lần trượt cũ để soi hồ sơ đang soạn." />
      <RouteSteps label="Cách Radar làm việc" steps={HOW} />
      <BidPicker {...choice}>
        {(bid) => (
          <>
            <div>
              <LinkButton to={`/ai-hub?bid=${bid.id}`}>Soạn hồ sơ ở AI Hub</LinkButton>
            </div>
            <ScanPanel key={bid.id} bidId={bid.id} />
          </>
        )}
      </BidPicker>
      <LossCasesPanel />
    </>
  );
}
