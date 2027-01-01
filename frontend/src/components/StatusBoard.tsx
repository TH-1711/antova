import type { ReactNode } from 'react';
import { Icon, type IconName } from '@/components/Icon';

const TONES = { danger: 'text-danger', warning: 'text-warning', success: 'text-success', neutral: 'text-muted' };

export type StatusItem = { label: string; count: number; tone: keyof typeof TONES };

type Props = { hero: ReactNode; title: string; icon: IconName; items: StatusItem[]; children?: ReactNode };

/** Dải tổng quan thấp ở đầu trang: số chính bên trái, phân loại nằm một hàng bên phải. */
export function StatusBoard({ hero, title, icon, items, children }: Props) {
  return (
    <div className="rounded-panel border-line grid overflow-hidden border *:first:rounded-none lg:grid-cols-[18rem_1fr]">
      {hero}
      <section aria-label={title} className="bg-surface grid min-w-0 content-center gap-2 px-5 py-3">
        <div className="flex flex-wrap items-center gap-x-6 gap-y-1">
          <h2 className="flex items-center gap-2 text-base">
            <Icon name={icon} />
            {title}
          </h2>
          <dl className="flex flex-wrap gap-x-5 gap-y-1">
            {items.map((item) => (
              <div key={item.label} className="flex flex-row-reverse items-baseline gap-1">
                <dt className="text-sm">{item.label}</dt>
                <dd className={`text-xl font-semibold tabular-nums ${TONES[item.tone]}`}>{item.count}</dd>
              </div>
            ))}
          </dl>
        </div>
        {children}
      </section>
    </div>
  );
}
