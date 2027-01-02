import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { Icon } from '@/components/Icon';
import { bidApi, type Bid } from '@/lib/bids';
import { useAction } from '@/lib/useAction';

type Props = { tenderId: string; tenderName: string; bid?: Bid; onChanged: () => void };

/** Ngôi sao quan tâm. Quan tâm là gói đã lưu, chưa GO hay NO GO, nên gói đã GO không có nút này. */
export function InterestToggle({ tenderId, tenderName, bid, onChanged }: Props) {
  const { pending, error, run } = useAction();
  const act = async (action: () => Promise<unknown>) => {
    await run(action);
    onChanged();
  };
  if (bid && bid.status !== 'SAVED') return <span className="text-muted">—</span>;
  return (
    <div className="grid justify-items-center gap-2">
      {bid ? (
        <ConfirmButton
          label={`Bỏ quan tâm: ${tenderName}`}
          question="Bỏ quan tâm gói này? Hồ sơ đã soạn cho gói (nếu có) sẽ mất."
          confirmText="Bỏ quan tâm"
          variant="interest"
          lift
          busy={pending}
          onConfirm={() => void act(() => bidApi.remove(bid.id))}
        >
          <span className="text-warning">
            <Icon name="star" filled />
          </span>
        </ConfirmButton>
      ) : (
        <Button
          variant="interest"
          lift
          aria-label={`Quan tâm: ${tenderName}`}
          disabled={pending}
          onClick={() => void act(() => bidApi.create(tenderId))}
        >
          <Icon name="star" />
        </Button>
      )}
      {error && <Alert>{error}</Alert>}
    </div>
  );
}
