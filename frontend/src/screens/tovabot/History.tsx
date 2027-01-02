import { BidPicker } from '@/components/BidPicker';
import { Panel } from '@/components/Panel';
import { QuestionList } from '@/components/QuestionList';
import { useBidChoice } from '@/lib/useBidChoice';
import { useQuestions } from '@/lib/useQuestions';

function Asked({ bidId }: { bidId: string }) {
  const chat = useQuestions(bidId);
  return (
    <Panel title="Lịch sử câu hỏi">
      <QuestionList questions={chat.runs} loaded={chat.loaded} error={chat.error} />
    </Panel>
  );
}

/** Tab Lịch sử: các câu đã hỏi TovaBot theo từng gói. */
export function History() {
  const choice = useBidChoice();
  return <BidPicker {...choice}>{(bid) => <Asked key={bid.id} bidId={bid.id} />}</BidPicker>;
}
