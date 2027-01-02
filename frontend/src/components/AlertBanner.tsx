import type { ReactNode } from 'react';
import tova from '@/assets/tova.webp';

type Props = { title: string; detail: string; action?: ReactNode };

/** Dải AI Alert: TovaBot báo việc mới cần người xử lý. */
export function AlertBanner({ title, detail, action }: Props) {
  return (
    <section
      aria-label="AI Alert"
      className="rounded-panel border-line bg-banner shadow-panel flex flex-wrap items-center gap-4 border px-4 py-3"
    >
      <img src={tova} alt="" className="size-14 object-contain" />
      <div className="min-w-0 flex-1">
        <p className="text-primary text-xs font-bold">AI Alert</p>
        <h2 className="wrap-break-word">{title}</h2>
        <p className="text-muted">{detail}</p>
      </div>
      {action}
    </section>
  );
}
