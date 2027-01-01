import type { ReactNode } from 'react';

type Props = { title: string; code?: string; description?: string; action?: ReactNode };

export function PageHeader({ title, code, description, action }: Props) {
  return (
    <header className="flex flex-wrap items-end justify-between gap-3">
      <div className="min-w-0">
        {code && <p className="text-muted wrap-break-word">{code}</p>}
        <h1 className="text-2xl font-semibold wrap-break-word">{title}</h1>
        {description && <p className="text-muted mt-1">{description}</p>}
      </div>
      {action}
    </header>
  );
}
