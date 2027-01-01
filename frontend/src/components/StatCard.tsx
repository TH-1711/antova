import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { Icon, type IconName } from '@/components/Icon';

const TONES = {
  danger: { card: 'border-danger/40', badge: 'bg-danger border-danger text-surface', text: 'text-danger' },
  warning: { card: 'border-warning/40', badge: 'bg-warning border-warning text-surface', text: 'text-ink' },
  success: { card: 'border-surface', badge: 'border-line text-success', text: 'text-ink' },
  primary: { card: 'border-surface', badge: 'border-line text-primary', text: 'text-ink' },
};

export type StatTone = keyof typeof TONES;

type Props = {
  icon: IconName;
  tone: StatTone;
  label: string;
  value: string;
  note?: string;
  tag?: ReactNode;
  /** Có thì hiện nút mũi tên mở trang chi tiết. */
  to?: string;
};

function Top({ icon, tone, label, to }: Pick<Props, 'icon' | 'tone' | 'label' | 'to'>) {
  return (
    <div className="flex items-center gap-2">
      <span className={`grid size-10 shrink-0 place-items-center rounded-full border ${TONES[tone].badge}`}>
        <Icon name={icon} />
      </span>
      <p className="min-w-0 font-medium">{label}</p>
      {to && (
        <Link
          to={to}
          aria-label={`Mở ${label}`}
          className="bg-canvas hover:bg-wash ml-auto grid size-10 shrink-0 place-items-center rounded-full"
        >
          <Icon name="open" />
        </Link>
      )}
    </div>
  );
}

/** Thẻ số liệu nổi bật ở đầu trang: số to nét mảnh. */
export function StatCard({ icon, tone, label, value, note, tag, to }: Props) {
  return (
    <div className={`rounded-panel bg-surface grid min-w-0 content-center gap-1 border px-4 py-3 ${TONES[tone].card}`}>
      <Top icon={icon} tone={tone} label={label} to={to} />
      <div className="flex flex-wrap items-baseline gap-2">
        <p className={`text-2xl font-semibold wrap-break-word tabular-nums ${TONES[tone].text}`}>{value}</p>
        {tag}
        {note && <p className="text-muted text-sm wrap-break-word">{note}</p>}
      </div>
    </div>
  );
}
