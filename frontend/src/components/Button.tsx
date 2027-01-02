import type { ButtonHTMLAttributes } from 'react';

const STYLES = {
  primary: 'bg-navy text-surface hover:bg-primary',
  secondary: 'border border-control bg-surface text-ink hover:border-primary',
  success: 'bg-success text-surface hover:brightness-85',
  danger: 'bg-danger text-surface hover:brightness-85',
  interest: 'border border-control bg-surface text-ink hover:border-warning hover:bg-warning/15 hover:text-warning',
};

/** Dáng nút, dùng chung cho Button và LinkButton. */
export const buttonClass = (variant: keyof typeof STYLES, lift = false) => {
  const motion = lift ? 'transition duration-150 motion-safe:enabled:hover:scale-110' : 'transition-colors';
  return `rounded-control inline-flex min-h-10 items-center justify-center gap-2 px-4 font-semibold ${motion} ${STYLES[variant]}`;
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
  return (
    <button
      type={type}
      disabled={disabled || busy}
      className={`${buttonClass(variant, lift)} disabled:opacity-60 ${className}`}
      {...rest}
    >
      {busy ? busyLabel : children}
    </button>
  );
}
