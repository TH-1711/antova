import type { ReactNode } from 'react';
import { Icon } from '@/components/Icon';
import { StatusBoard } from '@/components/StatusBoard';
import type { Capability } from '@/lib/capabilities';
import { daysUntil, formatDate, isPastDay } from '@/lib/format';
import { KINDS } from './kinds';

const EXPIRING_DAYS = 60;

const STATES = {
  expired: { label: 'Đã hết hạn', tone: 'danger', chip: 'bg-danger/10 text-danger' },
  expiring: { label: 'Sắp hết hạn', tone: 'warning', chip: 'bg-warning/10 text-warning' },
  valid: { label: 'Còn hạn', tone: 'success', chip: 'bg-success/10 text-success' },
} as const;
type State = keyof typeof STATES;
type Dated = Capability & { expiresOn: string };

function stateOf({ expiresOn }: Dated): State {
  if (isPastDay(expiresOn)) return 'expired';
  return daysUntil(expiresOn) <= EXPIRING_DAYS ? 'expiring' : 'valid';
}

function Row({ item }: { item: Dated }) {
  const state = stateOf(item);
  return (
    <li className="bg-canvas rounded-control flex flex-wrap items-center gap-3 p-3">
      <span className={`grid size-10 shrink-0 place-items-center rounded-full ${STATES[state].chip}`}>
        <Icon name={state === 'expired' ? 'alert' : 'clock'} />
      </span>
      <span className="min-w-0 flex-1">
        <span className="block font-semibold wrap-break-word">{item.name}</span>
        <span className="text-muted block text-sm">
          {KINDS.find((k) => k.value === item.kind)?.label} · hạn {formatDate(item.expiresOn)}
        </span>
      </span>
      <span className={`rounded-full px-3 py-0.5 text-sm font-semibold ${STATES[state].chip}`}>
        {state === 'expired' ? 'Cần gia hạn' : `Còn ${daysUntil(item.expiresOn)} ngày`}
      </span>
    </li>
  );
}

/** Hạn của giấy tờ: tổng quan ở trên, các mục cần lo xếp theo hạn ở dưới. */
export function ExpiryBoard({ items, hero }: { items: Capability[]; hero: ReactNode }) {
  const dated = items.filter((i): i is Dated => i.expiresOn !== null);
  const urgent = dated.filter((i) => stateOf(i) !== 'valid').sort((a, b) => a.expiresOn.localeCompare(b.expiresOn));
  const counts = (Object.keys(STATES) as State[]).map((s) => ({
    label: STATES[s].label,
    tone: STATES[s].tone,
    count: dated.filter((i) => stateOf(i) === s).length,
  }));
  return (
    <StatusBoard title="Hạn giấy tờ" icon="calendar" items={counts} hero={hero}>
      {urgent.length === 0 ? (
        <p className="text-muted">Không có giấy nào hết hạn trong {EXPIRING_DAYS} ngày tới.</p>
      ) : (
        <details>
          <summary className="text-primary min-h-8 cursor-pointer font-semibold">
            Xem {urgent.length} giấy cần lo
          </summary>
          <ul className="mt-2 grid gap-2">
            {urgent.map((item) => (
              <Row key={item.id} item={item} />
            ))}
          </ul>
        </details>
      )}
    </StatusBoard>
  );
}
