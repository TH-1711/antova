import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import type { Bid } from '@/lib/bids';
import { decideGo, decideNoGo } from '@/lib/decisions';
import { isClosed } from '@/lib/format';
import { useAction } from '@/lib/useAction';

type Props = { tender: { id: string; name: string; closingAt: string }; bid?: Bid; onChanged: () => void };

/** Quyết định ngay trên dòng danh sách, cho gói chưa GO hay NO GO. */
export function GoNoGoButtons({ tender, bid, onChanged }: Props) {
  const { pending, error, run } = useAction();
  const act = async (action: () => Promise<unknown>) => {
    await run(action);
    onChanged();
  };
  if (isClosed(tender.closingAt)) return <span className="text-muted">Đã đóng thầu</span>;
  return (
    <div className="grid justify-items-start gap-2">
      <div className="flex flex-wrap items-start gap-2">
        <Button
          variant="success"
          lift
          aria-label={`GO: ${tender.name}`}
          disabled={pending}
          onClick={() => void act(() => decideGo(tender.id, bid))}
        >
          GO
        </Button>
        <ConfirmButton
          variant="danger"
          lift
          label={`NO GO: ${tender.name}`}
          question="Ghi NO GO? Gói chuyển sang nhóm bị loại, hồ sơ đã soạn (nếu có) sẽ mất. NO GO mới lưu trên trình duyệt này."
          busy={pending}
          busyLabel="Đang ghi…"
          onConfirm={() => void act(() => decideNoGo(tender.id, bid))}
        >
          NO GO
        </ConfirmButton>
      </div>
      {error && <Alert>{error}</Alert>}
    </div>
  );
}
