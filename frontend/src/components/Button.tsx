import type { ButtonHTMLAttributes } from 'react';

const STYLES = {
  primary: 'bg-primary text-surface hover:bg-navy',
  secondary: 'border border-control bg-surface text-ink hover:border-primary',
};

type Props = ButtonHTMLAttributes<HTMLButtonElement> & {
  /** Mỗi vùng màn hình chỉ có một nút primary. */
  variant?: keyof typeof STYLES;
  /** Đang xử lý: khóa nút và đổi chữ thành busyLabel. */
  busy?: boolean;
  busyLabel?: string;
};

export function Button({
  variant = 'secondary',
  busy = false,
  busyLabel = 'Đang xử lý…',
  type = 'button',
  className = '',
  disabled,
  children,
  ...rest
}: Props) {
  return (
    <button
      type={type}
      disabled={disabled || busy}
      className={`rounded-control inline-flex min-h-11 items-center justify-center gap-2 px-4 font-semibold transition-colors disabled:opacity-60 ${STYLES[variant]} ${className}`}
      {...rest}
    >
      {busy ? busyLabel : children}
    </button>
  );
}
