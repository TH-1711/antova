import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { buttonClass } from '@/components/Button';
import { lookOf } from './buttonLook';
import { Icon } from './Icon';

type Props = { to: string; variant?: 'primary' | 'secondary'; children: ReactNode };

/** Chuyển trang nhưng trông như nút. Làm một việc thì dùng Button. */
export function LinkButton({ to, variant = 'secondary', children }: Props) {
  const look = lookOf(children);
  const tone = variant === 'secondary' ? (look?.tone ?? variant) : variant;
  return (
    <Link to={to} className={buttonClass(tone)}>
      {look && <Icon name={look.icon} />}
      {children}
    </Link>
  );
}
