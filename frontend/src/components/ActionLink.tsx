import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { lookOf } from './buttonLook';
import { Icon, type IconName } from './Icon';

type Props = {
  to: string;
  children: ReactNode;
  icon?: IconName;
  /** Tên đầy đủ cho trình đọc màn hình khi chữ trên nút quá ngắn. */
  label?: string;
  /** Câu giải thích hiện khi rê chuột. */
  tip?: string;
};

/** Nút nhỏ cho một việc mở trang khác, dùng trong dòng bảng và dòng danh sách thay cho chữ liên kết. */
export function ActionLink({ to, children, icon = 'next', label, tip }: Props) {
  const frame = lookOf(children)?.tone === 'add' ? 'border-primary bg-wash' : 'border-control bg-surface';
  return (
    <Link
      to={to}
      aria-label={label}
      data-tip={tip}
      className={`${frame} text-primary hover:border-primary hover:bg-wash rounded-control inline-flex min-h-9 items-center gap-1.5 border px-3 text-sm font-semibold whitespace-nowrap transition-colors`}
    >
      <Icon name={icon} />
      {children}
    </Link>
  );
}
