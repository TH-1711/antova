import type { ReactNode } from 'react';

type Props = { children: ReactNode; action?: ReactNode };

/** Báo lỗi kèm cách xử lý. */
export function Alert({ children, action }: Props) {
  return (
    <div
      role="alert"
      className="rounded-control border-danger/40 bg-danger/5 text-danger flex flex-wrap items-center justify-between gap-3 border px-4 py-3"
    >
      <p>{children}</p>
      {action}
    </div>
  );
}
