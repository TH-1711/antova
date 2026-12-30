import type { ReactNode } from 'react';
import { Icon } from '@/components/Icon';
import { LinkButton } from '@/components/LinkButton';

/** Nút quay lại. Bọc trong div để nút không bị kéo dài hết hàng khi nằm trong grid. */
export function BackLink({ to, children }: { to: string; children: ReactNode }) {
  return (
    <div>
      <LinkButton to={to}>
        <Icon name="back" />
        {children}
      </LinkButton>
    </div>
  );
}
