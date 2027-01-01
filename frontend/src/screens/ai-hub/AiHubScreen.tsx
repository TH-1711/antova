import { BidPicker } from '@/components/BidPicker';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { useBidChoice } from '@/lib/useBidChoice';
import { DraftBoard } from './DraftBoard';

export function AiHubScreen() {
  const choice = useBidChoice();
  return (
    <>
      <PageHeader title="AI Hub" description="AI soạn từng mục từ yêu cầu trong HSMT và năng lực công ty. Bạn duyệt trước khi dùng." />
      <BidPicker {...choice}>
        {(bid) => (
          <>
            <div>
              <LinkButton to={`/risk-radar?bid=${bid.id}`}>Xem rủi ro của gói</LinkButton>
            </div>
            <DraftBoard key={bid.id} bidId={bid.id} />
          </>
        )}
      </BidPicker>
    </>
  );
}
