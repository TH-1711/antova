import type { ReactNode } from 'react';
import { Link } from 'react-router';
import { Icon } from '@/components/Icon';

/** Link tới trang HSMT làm căn cứ. */
export function SourceLink({ to, children }: { to: string; children: ReactNode }) {
  return (
    <Link
      to={to}
      className="text-primary inline-flex min-h-11 min-w-11 items-center gap-1 font-semibold whitespace-nowrap underline"
    >
      <Icon name="book" />
      {children}
    </Link>
  );
}
