import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { STAGES, type DossierStage } from '@/lib/dossiers';
import { dossiersApi } from '@/lib/dossiersApi';
import { useQuery } from '@/lib/useQuery';

const STYLES = {
  done: 'border-line bg-surface text-success',
  current: 'border-primary bg-wash text-primary border-2 font-bold',
  next: 'border-line bg-surface text-muted',
  unbuilt: 'border-line bg-surface text-muted border-dashed',
};

function stateOf(at: number, current: number): keyof typeof STYLES {
  if (at === current) return 'current';
  if (STAGES[at]?.unbuilt) return 'unbuilt';
  return at < current ? 'done' : 'next';
}

function Steps({ stage }: { stage: DossierStage }) {
  const current = STAGES.findIndex((s) => s.id === stage);
  return (
    <ol aria-label="Giai đoạn hồ sơ" className="flex flex-wrap gap-2">
      {STAGES.map(({ id, label }, at) => {
        const state = stateOf(at, current);
        return (
          <li
            key={id}
            aria-current={state === 'current' ? 'step' : undefined}
            className={`rounded-control flex min-h-11 grow items-center justify-center gap-1 border px-3 ${STYLES[state]}`}
          >
            {state === 'done' && <Icon name="check" />}
            {at + 1}. {label}
            {state === 'done' && <span className="sr-only"> (đã xong)</span>}
            {state === 'unbuilt' && <span className="text-sm">(chưa có)</span>}
          </li>
        );
      })}
    </ol>
  );
}

/** Bảy giai đoạn của hồ sơ. Màn hẹp thì xuống hàng, không phải cuộn để tìm bước hiện tại. */
export function StageBar({ bidId, refreshKey }: { bidId: string; refreshKey: string }) {
  const { data, error, reload } = useQuery(`stage:${bidId}:${refreshKey}`, (signal) =>
    dossiersApi.stage(bidId, signal),
  );
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted">
        Đang tải giai đoạn hồ sơ…
      </p>
    );
  }
  return <Steps stage={data} />;
}
