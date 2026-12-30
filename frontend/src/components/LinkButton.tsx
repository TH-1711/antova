import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { buttonClass } from '@/components/Button';

type Props = { to: string; variant?: 'primary' | 'secondary'; children: ReactNode };

/** Chuyển trang nhưng trông như nút. Làm một việc thì dùng Button. */
export function LinkButton({ to, variant = 'secondary', children }: Props) {
  return (
    <Link to={to} className={buttonClass(variant)}>
      {children}
    </Link>
  );
}
