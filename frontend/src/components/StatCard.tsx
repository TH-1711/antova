import type { IconName } from '@/components/Icon';
import { IconBadge, type BadgeTone } from '@/components/IconBadge';

const TONES = {
  danger: { badge: 'danger', text: 'text-danger' },
  warning: { badge: 'warning', text: 'text-warning' },
  success: { badge: 'success', text: 'text-success' },
  primary: { badge: 'primary', text: 'text-primary' },
} satisfies Record<string, { badge: BadgeTone; text: string }>;

export type StatTone = keyof typeof TONES;

type Props = { icon: IconName; tone: StatTone; label: string; value: string; note?: string };

/** Thẻ số liệu nổi bật ở đầu trang. */
export function StatCard({ icon, tone, label, value, note }: Props) {
  return (
    <div className="rounded-panel bg-surface flex items-center gap-3 p-3 sm:pr-5">
      <IconBadge name={icon} tone={TONES[tone].badge} />
      <div>
        <p className="text-muted text-sm">{label}</p>
        <p className={`text-xl font-bold ${TONES[tone].text}`}>{value}</p>
        {note && <p className="text-muted text-sm">{note}</p>}
      </div>
    </div>
  );
}
