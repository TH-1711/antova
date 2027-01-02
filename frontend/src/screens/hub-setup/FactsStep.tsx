import { useNavigate } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { Panel } from '@/components/Panel';
import { capabilityApi, type Capability, type CapabilityKind } from '@/lib/capabilities';
import { FACT_KINDS, sendApi, type HubFacts } from '@/lib/hubSend';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';
import { ManualFacts } from './ManualFacts';
import { useFactDraft } from './useFactDraft';

type FormProps = { bidId: string; facts: HubFacts; capabilities: Capability[] };

function FactsForm({ bidId, facts, capabilities }: FormProps) {
  const draft = useFactDraft(facts, capabilities);
  const navigate = useNavigate();
  const { pending, error, run } = useAction();
  const confirm = () =>
    void run(async () => {
      await sendApi.confirmFacts(bidId, draft.items());
      await navigate(`/ai-hub/new?bid=${bidId}&step=review`);
    });
  return (
    <>
      <Panel title="3. Số liệu chung">
        <p className="text-muted mb-3">Agent của gói chỉ nhận những mục được chốt ở đây.</p>
        {capabilities.length === 0 && <p className="text-muted">Kho năng lực chưa có mục nào.</p>}
        <ul className="divide-line grid divide-y">
          {capabilities.map((c) => (
            <li key={c.id}>
              <label className="flex min-h-11 items-center gap-3 py-2">
                <input
                  type="checkbox"
                  className="accent-navy size-4 shrink-0"
                  checked={draft.picked.includes(c.id)}
                  onChange={() => draft.toggle(c.id)}
                />
                <span className="min-w-0 wrap-break-word">
                  <span className="font-semibold">{c.name}</span>
                  <span className="text-muted"> · {FACT_KINDS[c.kind as CapabilityKind]}</span>
                  {c.amount !== null && <span className="text-muted"> · {c.amount.toLocaleString('vi-VN')}</span>}
                </span>
              </label>
            </li>
          ))}
        </ul>
      </Panel>
      <ManualFacts items={draft.manual} onAdd={draft.add} onRemove={draft.remove} />
      {error && <Alert>{error}</Alert>}
      <div className="flex flex-wrap items-center justify-end gap-3">
        <p className="text-muted">{draft.items().length} mục sẽ chốt</p>
        {draft.items().length === 0 ? (
          <ConfirmButton
            danger={false}
            label="Chốt bảng trống"
            question="Agent sẽ không nhận số liệu nào của công ty."
            busy={pending}
            busyLabel="Đang chốt…"
            onConfirm={confirm}
          >
            Chốt bảng trống
          </ConfirmButton>
        ) : (
          <Button variant="primary" busy={pending} onClick={confirm}>
            Chốt số liệu
          </Button>
        )}
      </div>
    </>
  );
}

export function FactsStep({ bidId }: { bidId: string }) {
  const { data, error, reload } = useQuery(`hub-facts:${bidId}`, async (signal) => {
    const kinds = Object.keys(FACT_KINDS) as CapabilityKind[];
    const [facts, ...lists] = await Promise.all([
      sendApi.facts(bidId, signal),
      ...kinds.map((kind) => capabilityApi.list(kind, signal)),
    ]);
    return { facts: facts as HubFacts, capabilities: (lists as Capability[][]).flat() };
  });
  if (error && !data) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải số liệu…
      </p>
    );
  }
  return <FactsForm bidId={bidId} {...data} />;
}
