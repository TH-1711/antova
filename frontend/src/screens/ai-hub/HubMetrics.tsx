import { Icon, type IconName } from '@/components/Icon';

const TONES = {
  primary: 'bg-wash text-primary',
  success: 'bg-success/10 text-success',
  warning: 'bg-warning/10 text-warning',
};

export type Metric = { label: string; value: string; note: string; icon: IconName; tone: keyof typeof TONES };

/** Bốn số tóm tắt ở đầu trang Hub: nhãn, số lớn, đơn vị, icon ở góc phải. */
export function HubMetrics({ items }: { items: readonly Metric[] }) {
  return (
    <ul className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
      {items.map((m) => (
        <li key={m.label} className="rounded-panel border-line bg-surface flex items-start gap-3 border p-4">
          <div className="min-w-0 flex-1">
            <p className="text-muted truncate">{m.label}</p>
            <p className="text-3xl font-bold tabular-nums">{m.value}</p>
            <p className="text-muted truncate text-xs">{m.note}</p>
          </div>
          <span className={`rounded-control grid size-10 shrink-0 place-items-center ${TONES[m.tone]}`}>
            <Icon name={m.icon} />
          </span>
        </li>
      ))}
    </ul>
  );
}
