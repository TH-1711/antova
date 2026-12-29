import type { ReactNode } from 'react';

type Props = { title: string; description?: string; action?: ReactNode };

export function EmptyState({ title, description, action }: Props) {
  return (
    <div className="grid justify-items-center gap-2 px-4 py-12 text-center">
      <p className="font-semibold">{title}</p>
      {description && <p className="text-muted max-w-prose">{description}</p>}
      {action}
    </div>
  );
}
