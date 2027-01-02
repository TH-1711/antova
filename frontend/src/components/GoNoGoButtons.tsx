import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DeclineDialog } from '@/components/DeclineDialog';
import type { Bid } from '@/lib/bids';
import { decideGo } from '@/lib/decisions';
import { isClosed } from '@/lib/format';
import { useAction } from '@/lib/useAction';

type Props = { tender: { id: string; name: string; closingAt: string }; bid?: Bid; onChanged: () => void };

/** Quyết định ngay trên dòng danh sách, cho gói chưa GO hay NO GO. */
export function GoNoGoButtons({ tender, bid, onChanged }: Props) {
  const { pending, error, run } = useAction();
  const [declining, setDeclining] = useState(false);
  const act = async (action: () => Promise<unknown>) => {
    await run(action);
    onChanged();
  };
  if (isClosed(tender.closingAt)) return <span className="text-muted">Đã đóng thầu</span>;
  // Quay lại thì tải lại luôn: đồng nghiệp có thể vừa tham gia gói này.
  const back = () => {
    setDeclining(false);
    onChanged();
  };
  return (
    <div className="grid justify-items-center gap-2">
      <div className="flex flex-wrap items-start gap-2 md:flex-nowrap">
        <Button
          variant="success"
          lift
          aria-label={`GO: ${tender.name}`}
          disabled={pending}
          onClick={() => void act(() => decideGo(tender.id, bid))}
        >
          GO
        </Button>
        <Button
          variant="danger"
          lift
          aria-label={`NO GO: ${tender.name}`}
          disabled={pending}
          onClick={() => setDeclining(true)}
        >
          NO GO
        </Button>
      </div>
      {error && <Alert>{error}</Alert>}
      {declining && <DeclineDialog tender={tender} onSaved={onChanged} onCancel={back} />}
    </div>
  );
}
