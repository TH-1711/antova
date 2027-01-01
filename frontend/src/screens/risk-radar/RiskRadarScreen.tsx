import { BidPicker } from '@/components/BidPicker';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { useBidChoice } from '@/lib/useBidChoice';
import { LossCasesPanel } from './LossCasesPanel';
import { ScanPanel } from './ScanPanel';

export function RiskRadarScreen() {
  const choice = useBidChoice();
  return (
    <>
      <PageHeader title="Radar Rủi Ro" description="So hồ sơ đang soạn với các ca trượt thầu cũ." />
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
