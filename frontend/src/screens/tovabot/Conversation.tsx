import { AskForm } from '@/components/AskForm';
import { Panel } from '@/components/Panel';
import { QuestionList } from '@/components/QuestionList';
import { useQuestions } from '@/lib/useQuestions';

export function Conversation({ bidId }: { bidId: string }) {
  const chat = useQuestions(bidId);
  return (
    <>
      <Panel title="Đặt câu hỏi">
        <AskForm {...chat} />
      </Panel>
      <Panel title="Câu hỏi gần đây">
        <QuestionList questions={chat.runs} loaded={chat.loaded} error={chat.error} />
      </Panel>
    </>
  );
}
