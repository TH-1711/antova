import type { ButtonHTMLAttributes } from 'react';
import { lookOf } from './buttonLook';
import { Icon } from './Icon';

const STYLES = {
  primary: 'bg-navy text-surface hover:bg-primary',
  secondary: 'border border-control bg-surface text-ink hover:border-primary',
  success: 'bg-success text-surface hover:brightness-85',
  danger: 'bg-danger text-surface hover:brightness-85',
  add: 'border border-primary bg-wash text-primary hover:bg-primary/15',
  edit: 'border border-control bg-surface text-primary hover:border-primary hover:bg-wash',
  remove: 'border border-danger bg-danger/10 text-danger hover:bg-danger hover:text-surface',
  interest: 'text-ink hover:bg-warning/15 hover:text-warning',
};

/** Dáng nút, dùng chung cho Button và LinkButton. */
export const buttonClass = (variant: keyof typeof STYLES, lift = false) => {
  const motion = lift ? 'transition duration-150 motion-safe:enabled:hover:scale-110' : 'transition-colors';
  return `rounded-control inline-flex min-h-10 items-center justify-center gap-2 px-4 font-semibold whitespace-nowrap ${motion} ${STYLES[variant]}`;
};

type Props = ButtonHTMLAttributes<HTMLButtonElement> & {
  /** Mỗi vùng màn hình chỉ có một nút primary. */
  variant?: keyof typeof STYLES;
  /** Đang xử lý: khóa nút và đổi chữ thành busyLabel. */
  busy?: boolean;
  busyLabel?: string;
  /** Phóng nhẹ khi rê chuột, cho nút nhỏ trong dòng danh sách. */
  lift?: boolean;
};

export function Button({
  variant = 'secondary',
  busy = false,
  busyLabel = 'Đang xử lý…',
  type = 'button',
  className = '',
  lift,
  disabled,
  children,
  ...rest
}: Props) {
  const look = lookOf(children);
  // Màu do chỗ gọi đặt (primary, danger…) được giữ; nút thường thì lấy màu theo loại việc.
  const tone = variant === 'secondary' ? (look?.tone ?? variant) : variant;
  return (
    <button
      type={type}
      disabled={disabled || busy}
      className={`${buttonClass(tone, lift)} disabled:opacity-60 ${className}`}
      {...rest}
    >
      {!busy && look && <Icon name={look.icon} />}
      {busy ? busyLabel : children}
    </button>
  );
}
