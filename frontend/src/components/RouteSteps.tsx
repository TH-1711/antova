import { Icon, type IconName } from '@/components/Icon';

export type RouteStep = { title: string; note: string; icon: IconName; state: 'done' | 'current' | 'todo' };

const STATES = {
  done: 'bg-success/10 border-transparent text-success',
  current: 'bg-navy border-navy text-surface',
  todo: 'bg-surface border-line text-muted',
};

/** Lộ trình một hàng. Bước đang chờ người dùng được tô đậm. */
export function RouteSteps({ label, steps }: { label: string; steps: readonly RouteStep[] }) {
  return (
    <ol aria-label={label} className="flex flex-wrap items-center gap-2">
      {steps.map((step) => (
        <li
          key={step.title}
          title={step.note}
          aria-current={step.state === 'current' ? 'step' : undefined}
          className={`flex items-center gap-2 rounded-full border px-3 py-1 text-sm font-medium ${STATES[step.state]}`}
        >
          <Icon name={step.state === 'done' ? 'check' : step.icon} />
          {step.title}
        </li>
      ))}
    </ol>
  );
}
