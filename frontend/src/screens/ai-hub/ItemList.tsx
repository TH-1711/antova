import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { TextField } from '@/components/TextField';
import type { Draft } from '@/lib/aiHub';
import { dossierItemApi, type DossierItem } from '@/lib/dossierItems';
import { useSession } from '@/lib/session';
import { useSubmit } from '@/lib/useSubmit';
import { ItemRow } from './ItemRow';
import { PricePanel } from './PricePanel';

type Props = { bidId: string; locked: boolean; items: DossierItem[]; drafts: Draft[]; onChanged: () => void };

function AddItem({ bidId, onChanged }: { bidId: string; onChanged: () => void }) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await dossierItemApi.add(bidId, { name: String(form.get('name') ?? ''), required: false });
    onChanged();
  });
  return (
    <form onSubmit={(e) => void onSubmit(e)} className="grid justify-items-start gap-2 pt-3">
      <TextField label="Thêm mục hồ sơ" name="name" required maxLength={200} error={fields.name} />
      {error && <Alert>{error}</Alert>}
      <Button type="submit" busy={pending}>
        Thêm mục
      </Button>
    </form>
  );
}

/** Danh mục hồ sơ của gói: mục nào còn thiếu, mục nào đã đủ. */
export function ItemList({ bidId, locked, items, drafts, onChanged }: Props) {
  const admin = useSession()?.user.role === 'ADMIN';
  const active = items.filter((i) => i.removedReason === null);
  return (
    <Panel title={`Bộ hồ sơ dự thầu · ${active.length} mục`}>
      {locked && <p className="text-muted">Hồ sơ đã khóa hoặc đã nộp nên danh mục không đổi được.</p>}
      <ul>
        {items.map((item) => (
          <ItemRow key={item.id} bidId={bidId} locked={locked} item={item} drafts={drafts} onChanged={onChanged} />
        ))}
      </ul>
      {admin && active.some((i) => i.kind === 'PRICE') && <PricePanel bidId={bidId} onSaved={onChanged} />}
      {!locked && <AddItem bidId={bidId} onChanged={onChanged} />}
    </Panel>
  );
}
