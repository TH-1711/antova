import { useState } from 'react';
import tova from '@/assets/tova.webp';
import { QuestionList } from '@/components/QuestionList';
import type { Bid } from '@/lib/bids';
import { companyBids } from '@/lib/opportunities';
import type { QuickKey } from '@/lib/quickAnswers';
import { useQuery } from '@/lib/useQuery';
import { useQuestions } from '@/lib/useQuestions';
import { Composer } from './Composer';
import { QuickChips, QuickReply } from './Quick';

/** Gói ứng với trang đang mở, không có thì lấy gói đầu tiên. */
function bidAt(path: string, bids: readonly Bid[]) {
  const id = path.split('/')[2];
  return bids.find((b) => b.id === id || b.tender.id === id) ?? bids[0];
}

function Empty() {
  return (
    <div className="m-auto grid justify-items-center gap-2 text-center">
      <img src={tova} alt="" className="size-24 object-contain" />
      <p className="font-bold">Bạn cần kiểm tra gì?</p>
      <p className="text-muted text-xs">Câu trả lời kèm liên kết tới nguồn.</p>
    </div>
  );
}

type TalkProps = { bids: readonly Bid[]; bidId: string; onChoose: (id: string) => void };

function Talk({ bids, bidId, onChoose }: TalkProps) {
  const chat = useQuestions(bidId);
  const [quick, setQuick] = useState<QuickKey>();
  const [asked, setAsked] = useState(false);
  const pick = (key: QuickKey) => {
    setQuick(key);
    setAsked(false);
  };
  const ask = async () => {
    setQuick(undefined);
    setAsked(true);
    await chat.onAsk();
  };
  return (
    <>
      <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-4">
        {quick && <QuickReply kind={quick} />}
        {asked && (
          <QuestionList chat questions={chat.runs} loaded={chat.loaded} error={chat.error} sending={chat.sending} />
        )}
        {!quick && !asked && <Empty />}
      </div>
      <div className="border-line grid grid-cols-[minmax(0,1fr)] gap-3 border-t p-3">
        <QuickChips onPick={pick} />
        <Composer chat={{ ...chat, onAsk: ask }} bids={bids} bidId={bidId} onChoose={onChoose} />
      </div>
    </>
  );
}

export function DockChat({ path }: { path: string }) {
  const { data, error } = useQuery('dock-bids', async (signal) =>
    (await companyBids(signal)).filter((b) => b.status !== 'SAVED'),
  );
  const [chosen, setChosen] = useState<string>();
  const bid = data && (data.find((b) => b.id === chosen) ?? bidAt(path, data));
  if (bid && data) return <Talk key={bid.id} bids={data} bidId={bid.id} onChoose={setChosen} />;
  return (
    <div className="flex min-h-0 flex-1 flex-col gap-3 overflow-y-auto p-4">
      <p role="status" className="text-muted text-center">
        {error || (data ? 'Chưa có gói nào để hỏi.' : 'Đang tải gói thầu…')}
      </p>
      <Empty />
    </div>
  );
}
