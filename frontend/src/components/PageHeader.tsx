import type { ReactNode } from 'react';

type Props = { title: string; code?: string; description?: string; action?: ReactNode };

export function PageHeader({ title, code, description, action }: Props) {
  return (
    <header className="mb-1 flex flex-wrap items-start justify-between gap-3">
      <div className="min-w-0 flex-1 basis-64">
        {code && <p className="text-muted truncate">{code}</p>}
        <h1 className="text-3xl leading-tight truncate">{title}</h1>
        {description && <p className="text-muted mt-1">{description}</p>}
      </div>
      {action}
    </header>
  );
}
