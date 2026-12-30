import { Icon } from '@/components/Icon';
import { MOCK_STAGE, STAGES } from '@/lib/dossiers';

const STYLES = {
  done: 'border-line bg-surface text-success',
  current: 'border-primary bg-wash text-primary border-2 font-bold',
  next: 'border-line bg-surface text-muted',
};

const stateOf = (step: number) => (step < MOCK_STAGE ? 'done' : step === MOCK_STAGE ? 'current' : 'next');

/** Bảy giai đoạn của hồ sơ. Màn hẹp thì xuống hàng, không phải cuộn để tìm bước hiện tại. */
export function StageBar() {
  return (
    <div className="grid gap-2">
      <p className="text-muted">Giai đoạn là dữ liệu mẫu</p>
      <ol aria-label="Giai đoạn hồ sơ" className="flex flex-wrap gap-2">
        {STAGES.map((stage, at) => {
          const state = stateOf(at + 1);
          return (
            <li
              key={stage}
              aria-current={state === 'current' ? 'step' : undefined}
              className={`rounded-control flex min-h-11 grow items-center justify-center gap-1 border px-3 ${STYLES[state]}`}
            >
              {state === 'done' && <Icon name="check" />}
              {at + 1}. {stage}
              {state === 'done' && <span className="sr-only"> (đã xong)</span>}
            </li>
          );
        })}
      </ol>
    </div>
  );
}
