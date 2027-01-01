import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { noGoApi } from '@/lib/matching';
import { useAction } from '@/lib/useAction';

/** Gói đã chọn NO GO. Quyết định này mới là dữ liệu mẫu và đổi lại được. */
export function NoGoState({ tenderId, onChanged }: { tenderId: string; onChanged: () => void }) {
  const { pending, error, run } = useAction();
  const undo = async () => {
    if (await run(() => noGoApi.set(tenderId, false))) onChanged();
  };
  return (
    <div className="flex flex-wrap items-center gap-3">
      <Tag tone="danger">NO GO</Tag>
      <Tag tone="warning">Dữ liệu mẫu</Tag>
      <Button disabled={pending} onClick={() => void undo()}>
        Bỏ NO GO
      </Button>
      {error && <Alert>{error}</Alert>}
    </div>
  );
}
