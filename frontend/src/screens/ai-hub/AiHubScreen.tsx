import { BidPicker } from '@/components/BidPicker';
import { PageHeader } from '@/components/PageHeader';
import { useBidChoice } from '@/lib/useBidChoice';
import { DraftBoard } from './DraftBoard';

export function AiHubScreen() {
  const choice = useBidChoice();
  return (
    <>
      <PageHeader title="AI Hub" description="AI soạn từng mục từ yêu cầu trong HSMT và năng lực công ty. Bạn duyệt trước khi dùng." />
      <BidPicker {...choice}>{(bid) => <DraftBoard key={bid.id} bidId={bid.id} />}</BidPicker>
    </>
  );
}
