import type { ReactNode } from 'react';
import { Icon, type IconName } from '@/components/Icon';
import type { BadgeTone } from '@/components/IconBadge';

const ICON_TONES: Record<BadgeTone, string> = {
  primary: 'text-primary',
  surface: 'text-primary',
  success: 'text-success',
  warning: 'text-warning',
  danger: 'text-danger',
};

type Props = {
  title?: string;
  icon?: IconName;
  tone?: BadgeTone;
  action?: ReactNode;
  /** Dải tab sát mép trên của khối, dùng `TabLinks variant="inset"`. */
  tabs?: ReactNode;
  children: ReactNode;
};

/** Khối nội dung. Không lồng Panel trong Panel. */
export function Panel({ title, icon, tone = 'primary', action, tabs, children }: Props) {
  return (
    <section className="rounded-panel border-line bg-surface min-w-0 border">
      {tabs}
      <div className="p-4 sm:p-5">
        {(title || action) && (
          <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
            {title && (
              <div className="flex min-w-0 items-center gap-2">
                {icon && (
                  <span className={ICON_TONES[tone]}>
                    <Icon name={icon} />
                  </span>
                )}
                <h2 className="min-w-0 wrap-break-word">{title}</h2>
              </div>
            )}
            {action}
          </div>
        )}
        {children}
      </div>
    </section>
  );
}
