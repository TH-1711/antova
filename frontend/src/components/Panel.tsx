import type { ReactNode } from 'react';

type Props = { title?: string; action?: ReactNode; children: ReactNode };

/** Khối nội dung. Không lồng Panel trong Panel. */
export function Panel({ title, action, children }: Props) {
  return (
    <section className="rounded-panel border-line bg-surface border p-4 sm:p-6">
      {(title || action) && (
        <div className="mb-4 flex flex-wrap items-center justify-between gap-3">
          {title && <h2>{title}</h2>}
          {action}
        </div>
      )}
      {children}
    </section>
  );
}
