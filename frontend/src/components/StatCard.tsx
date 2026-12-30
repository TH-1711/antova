import type { IconName } from '@/components/Icon';
import { IconBadge, type BadgeTone } from '@/components/IconBadge';

const TONES = {
  danger: { card: 'border-danger/30 bg-danger/5', badge: 'danger', text: 'text-danger' },
  warning: { card: 'border-warning/30 bg-warning/5', badge: 'warning', text: 'text-warning' },
  success: { card: 'border-success/30 bg-success/5', badge: 'success', text: 'text-success' },
  primary: { card: 'border-primary/30 bg-wash', badge: 'surface', text: 'text-primary' },
} satisfies Record<string, { card: string; badge: BadgeTone; text: string }>;

export type StatTone = keyof typeof TONES;

type Props = { icon: IconName; tone: StatTone; label: string; value: string; note?: string };

/** Thẻ số liệu nổi bật ở đầu trang. */
export function StatCard({ icon, tone, label, value, note }: Props) {
  return (
    <div className={`rounded-panel flex items-center gap-3 border p-3 shadow-sm sm:pr-5 ${TONES[tone].card}`}>
      <IconBadge name={icon} tone={TONES[tone].badge} />
      <div>
        <p className="text-muted text-sm">{label}</p>
        <p className={`text-xl font-bold ${TONES[tone].text}`}>{value}</p>
        {note && <p className="text-muted text-sm">{note}</p>}
      </div>
    </div>
  );
}
