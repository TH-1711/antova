import type { ReactNode } from 'react';
import { Icon, type IconName } from '@/components/Icon';

const TONES = {
  neutral: 'bg-canvas text-muted',
  info: 'bg-wash text-primary',
  success: 'bg-success/10 text-success',
  warning: 'bg-warning/10 text-warning',
  danger: 'bg-danger/10 text-danger',
};

type Props = { tone?: keyof typeof TONES; icon?: IconName; children: ReactNode };

/** Nhãn trạng thái. Luôn có chữ, không chỉ dùng màu. */
export function Tag({ tone = 'neutral', icon, children }: Props) {
  // Không có icon thì hiện chấm tròn, để mọi nhãn cùng một dáng.
  const layout = icon ? '[&>svg]:size-4' : 'before:size-1.5 before:rounded-full before:bg-current';
  return (
    <span
      className={`inline-flex items-center gap-1.5 rounded-full whitespace-nowrap px-2.5 py-0.5 text-sm font-semibold ${layout} ${TONES[tone]}`}
    >
      {icon && <Icon name={icon} />}
      {children}
    </span>
  );
}
