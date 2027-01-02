import { useState } from 'react';
import { Link } from 'react-router';
import tova from '@/assets/tova.webp';
import type { InboxItem } from '@/lib/inbox';
import { useSession } from '@/lib/session';
import { useBidChoice } from '@/lib/useBidChoice';
import { useQuestions } from '@/lib/useQuestions';
import { Composer, type BidOption } from './Composer';
import { HubBox, TodoBox } from './HomeBoxes';
import { ChatThread, type Session } from './ChatThread';
import { QuickChips } from './Quick';

type TalkProps = {
  bids: readonly BidOption[];
  bidId: string;
  onChoose: (id: string) => void;
  session?: Session;
  onSession: (next?: Session) => void;
};

/** Một chỗ giữ câu đang soạn cho cả màn chào lẫn khung trò chuyện, nên đổi màn không mất chữ. */
function Talk({ session, onSession, ...picker }: TalkProps) {
  const chat = useQuestions(picker.bidId);
  const old = () => chat.runs.map((run) => run.id);
  const asking = {
    ...chat,
    onAsk: async () => {
      if (!session) onSession({ old: old() });
      await chat.onAsk();
    },
  };
  if (session) return <ChatThread {...picker} chat={asking} session={session} onNew={() => onSession(undefined)} />;
  return (
    <div className="mx-auto grid w-full max-w-3xl grid-cols-[minmax(0,1fr)] gap-4">
      <Composer chat={asking} {...picker} />
      <QuickChips onPick={(quick) => onSession({ quick, old: old() })} />
    </div>
  );
}

function Hello({ waiting }: { waiting: number }) {
  const name = useSession()?.user.fullName.trim().split(/\s+/).at(-1);
  return (
    <header className="grid justify-items-center gap-2 text-center">
      <img src={tova} alt="" className="size-28 object-contain" />
      <h1 className="text-navy text-3xl wrap-break-word">Xin chào, {name}!</h1>
      <p className="text-muted text-base">
        {waiting > 0 ? `Bạn có ${waiting} việc cần chú ý hôm nay.` : 'Hôm nay chưa có việc nào chờ bạn.'}
      </p>
    </header>
  );
}

/** Tab Trò chuyện: lời chào, ô hỏi, câu hỏi nhanh, việc cần làm và tiến độ Hub. */
export function ChatHome({ items }: { items: readonly InboxItem[] }) {
  const { bids, selected, error, onChoose } = useBidChoice();
  const [session, setSession] = useState<Session>();
  return (
    <div className="mx-auto grid w-full max-w-5xl grid-cols-[minmax(0,1fr)] gap-5">
      {!session && <Hello waiting={items.length} />}
      {selected && bids && (
        <Talk
          key={selected.id}
          bids={bids}
          bidId={selected.id}
          onChoose={onChoose}
          session={session}
          onSession={setSession}
        />
      )}
      {!selected && (
        <p role="status" className="text-muted text-center">
          {error || (bids ? 'Chưa có gói nào để hỏi. Thêm một gói ở ' : 'Đang tải gói thầu…')}
          {bids && !error && (
            <Link to="/tenders" className="text-primary font-semibold underline">
              Thông tin thầu
            </Link>
          )}
        </p>
      )}
      {!session && (
        <div className="grid grid-cols-[minmax(0,1fr)] items-start gap-4 xl:grid-cols-2">
          <TodoBox items={items} />
          <HubBox />
        </div>
      )}
    </div>
  );
}
