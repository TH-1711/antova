import tova from '@/assets/tova.webp';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { QuestionList } from '@/components/QuestionList';
import type { useQuestions } from '@/lib/useQuestions';
import type { QuickKey } from '@/lib/quickAnswers';
import { Composer, type BidOption } from './Composer';
import { QuickReply } from './Quick';

/** Một cuộc trò chuyện đang mở: câu hỏi nhanh đã mở đầu (nếu có) và các câu cũ không hiện lại. */
export type Session = { quick?: QuickKey; old: readonly string[] };

type Props = {
  chat: ReturnType<typeof useQuestions>;
  bids: readonly BidOption[];
  bidId: string;
  onChoose: (id: string) => void;
  session: Session;
  onNew: () => void;
};

/** Khung trò chuyện: tên TovaBot ở trên, tin nhắn ở giữa, ô hỏi bám đáy màn hình. */
export function ChatThread({ chat, bids, bidId, onChoose, session, onNew }: Props) {
  return (
    <div className="mx-auto grid min-h-[calc(100dvh-15rem)] w-full max-w-4xl grid-cols-[minmax(0,1fr)] grid-rows-[auto_1fr_auto] gap-4">
      <header className="flex items-center gap-3">
        <img src={tova} alt="" className="size-14 object-contain" />
        <h1 className="text-navy text-2xl">TovaBot</h1>
        <Button className="ml-auto" onClick={onNew}>
          <Icon name="plus" />
          Cuộc trò chuyện mới
        </Button>
      </header>
      <div className="grid content-start gap-4">
        {session.quick && <QuickReply key={session.quick} kind={session.quick} />}
        <QuestionList
          chat
          questions={chat.runs.filter((run) => !session.old.includes(run.id))}
          loaded={chat.loaded}
          error={chat.error}
          sending={chat.sending}
        />
      </div>
      <div className="sticky bottom-3 z-10 grid gap-2">
        <Composer chat={chat} bids={bids} bidId={bidId} onChoose={onChoose} />
        <p className="text-muted text-center text-xs">Kiểm tra nguồn trước khi quyết định.</p>
      </div>
    </div>
  );
}
