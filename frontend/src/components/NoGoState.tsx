import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { decisionApi, type Decision } from '@/lib/decisions';
import { useAction } from '@/lib/useAction';

/** Gói công ty đã chọn NO GO, kèm lý do nếu có. Đổi lại được. */
export function NoGoState({ decision, onChanged }: { decision: Decision; onChanged: () => void }) {
  const { pending, error, run } = useAction();
  const undo = async () => {
    if (await run(() => decisionApi.undo(decision.tenderId))) onChanged();
  };
  return (
    <div className="grid min-w-0 gap-2">
      <div className="flex flex-wrap items-center gap-3">
        <Tag tone="danger">NO GO</Tag>
        <Button disabled={pending} onClick={() => void undo()}>
          Bỏ NO GO
        </Button>
      </div>
      {decision.reason && (
        <p className="max-w-prose text-sm wrap-anywhere whitespace-pre-line">Lý do: {decision.reason}</p>
      )}
      {error && <Alert>{error}</Alert>}
    </div>
  );
}
