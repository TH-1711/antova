import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { AGENT_STATES, agentState } from '@/lib/agents';
import type { Draft } from '@/lib/aiHub';
import { dossierItemApi, type DossierItem } from '@/lib/dossierItems';
import { hubLink } from '@/lib/hubs';
import { useAction } from '@/lib/useAction';

type Props = { bidId: string; locked: boolean; item: DossierItem; drafts: Draft[]; onChanged: () => void };

function stateOf(item: DossierItem, drafts: Draft[]) {
  const mine = drafts.filter((d) => d.dossierItemId === item.id);
  if (item.draftKind && mine.length > 0) return AGENT_STATES[agentState(mine, item.draftKind)];
  return item.files.length > 0
    ? { label: 'Đã có file', tone: 'success' as const }
    : { label: 'Còn thiếu', tone: 'warning' as const };
}

function Actions({ bidId, item, onChanged }: Omit<Props, 'drafts' | 'locked'>) {
  const { pending, error, run } = useAction();
  const send = (call: () => Promise<unknown>) =>
    void run(async () => {
      await call();
      onChanged();
    });

  function remove() {
    const reason = item.required ? window.prompt(`Lý do bỏ mục "${item.name}" (bắt buộc)`) : '';
    if (reason !== null) send(() => dossierItemApi.remove(bidId, item.id, reason));
  }

  function upload(file: File) {
    const form = new FormData();
    form.set('file', file);
    send(() => dossierItemApi.attach(bidId, item.id, form));
  }

  if (item.removedReason !== null) {
    return (
      <Button busy={pending} onClick={() => send(() => dossierItemApi.restore(bidId, item))}>
        Đưa lại
      </Button>
    );
  }
  return (
    <div className="grid gap-2">
      <div className="flex flex-wrap items-center gap-2">
        <label className="text-sm font-semibold">
          Tải file vào mục {item.name}
          <input
            type="file"
            disabled={pending}
            className="block min-h-11 font-normal"
            onChange={(e) => e.target.files?.[0] && upload(e.target.files[0])}
          />
        </label>
        <Button disabled={pending} onClick={remove}>
          Bỏ mục
        </Button>
      </div>
      {error && <Alert>{error}</Alert>}
    </div>
  );
}

export function ItemRow({ bidId, locked, item, drafts, onChanged }: Props) {
  const removed = item.removedReason !== null;
  const state = stateOf(item, drafts);
  return (
    <li className="border-line grid min-w-0 gap-2 border-b py-3">
      <div className="flex flex-wrap items-center gap-2">
        {item.draftKind && !removed ? (
          <Link to={hubLink(bidId, { tab: 'docs', doc: item.id })} className="text-primary font-semibold underline">
            {item.position}. {item.name}
          </Link>
        ) : (
          <span className="font-semibold">
            {item.position}. {item.name}
          </span>
        )}
        <Tag tone={removed ? 'neutral' : state.tone}>{removed ? 'Đã bỏ' : state.label}</Tag>
        {!item.required && <span className="text-muted text-sm">Theo nhu cầu</span>}
      </div>
      {removed && <p className="text-muted">Lý do: {item.removedReason}</p>}
      {item.files.length > 0 && <p className="text-muted">File: {item.files.map((f) => f.fileName).join(', ')}</p>}
      {!locked && <Actions bidId={bidId} item={item} onChanged={onChanged} />}
    </li>
  );
}
