import { BidPicker } from '@/components/BidPicker';
import { PageHeader } from '@/components/PageHeader';
import { useBidChoice } from '@/lib/useBidChoice';
import { LossCasesPanel } from './LossCasesPanel';
import { ScanPanel } from './ScanPanel';

export function RiskRadarScreen() {
  const choice = useBidChoice();
  return (
    <>
      <PageHeader title="Radar Rủi Ro" description="So hồ sơ đang soạn với các ca trượt thầu cũ." />
      <BidPicker {...choice}>{(bid) => <ScanPanel key={bid.id} bidId={bid.id} />}</BidPicker>
      <LossCasesPanel />
    </>
  );
}
