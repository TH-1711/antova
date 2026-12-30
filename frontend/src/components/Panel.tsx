import type { ReactNode } from 'react';
import type { IconName } from '@/components/Icon';
import { IconBadge, type BadgeTone } from '@/components/IconBadge';

type Props = { title?: string; icon?: IconName; tone?: BadgeTone; action?: ReactNode; children: ReactNode };

/** Khối nội dung. Không lồng Panel trong Panel. */
export function Panel({ title, icon, tone, action, children }: Props) {
  return (
    <section className="rounded-panel border-line bg-surface border p-4 sm:p-6">
      {(title || action) && (
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          {title && (
            <div className="flex min-w-0 items-center gap-3">
              {icon && <IconBadge name={icon} tone={tone} />}
              <h2 className="min-w-0 wrap-break-word">{title}</h2>
            </div>
          )}
          {action}
        </div>
      )}
      {children}
    </section>
  );
}
