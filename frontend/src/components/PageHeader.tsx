import type { ReactNode } from 'react';

type Props = { title: string; description?: string; action?: ReactNode };

export function PageHeader({ title, description, action }: Props) {
  return (
    <header className="flex flex-wrap items-end justify-between gap-3">
      <div className="min-w-0">
        <h1>{title}</h1>
        {description && <p className="text-muted mt-1">{description}</p>}
      </div>
      {action}
    </header>
  );
}
