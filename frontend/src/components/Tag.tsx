import type { ReactNode } from 'react';
import { Icon, type IconName } from '@/components/Icon';

const TONES = {
  neutral: 'bg-canvas text-muted',
  info: 'bg-wash text-primary',
  success: 'bg-success/10 text-success',
  warning: 'bg-warning/10 text-warning',
  danger: 'bg-danger/10 text-danger',
  /** Nền đặc, cho trạng thái cần thấy ngay khi quét danh sách. */
  open: 'bg-success text-surface',
};

type Props = { tone?: keyof typeof TONES; icon?: IconName; children: ReactNode };

/** Nhãn trạng thái. Luôn có chữ, không chỉ dùng màu. */
export function Tag({ tone = 'neutral', icon, children }: Props) {
  const layout = icon ? 'inline-flex items-center gap-1 [&>svg]:size-4' : 'inline-block';
  return (
    <span className={`rounded-full whitespace-nowrap px-3 py-0.5 text-sm font-semibold ${layout} ${TONES[tone]}`}>
      {icon && <Icon name={icon} />}
      {children}
    </span>
  );
}
