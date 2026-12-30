import { BidPicker } from '@/components/BidPicker';
import { PageHeader } from '@/components/PageHeader';
import { useBidChoice } from '@/lib/useBidChoice';
import { Conversation } from './Conversation';

export function TovabotScreen() {
  const choice = useBidChoice();
  return (
    <>
      <PageHeader title="TovaBot" description="Hỏi về gói thầu và hồ sơ. Mỗi câu trả lời có dẫn nguồn để bạn kiểm tra." />
      <BidPicker {...choice}>{(bid) => <Conversation key={bid.id} bidId={bid.id} />}</BidPicker>
    </>
  );
}
