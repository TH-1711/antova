import type { ReactNode } from 'react';

export function DescriptionList({ items }: { items: readonly { term: string; value: ReactNode }[] }) {
  return (
    <dl className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
      {items.map((i) => (
        <div key={i.term} className="min-w-0">
          <dt className="text-muted text-sm">{i.term}</dt>
          <dd className="font-semibold wrap-break-word">{i.value}</dd>
        </div>
      ))}
    </dl>
  );
}
