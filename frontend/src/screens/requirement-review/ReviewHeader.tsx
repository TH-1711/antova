import type { Requirement } from '@/lib/api';

type Props = { requirements: Requirement[] };

/** Tiến độ xác nhận. Tên gói và hạn đóng nằm ở phần đầu chung của trang gói. */
export function ReviewHeader({ requirements }: Props) {
  const confirmed = requirements.filter((r) => r.confirmed).length;
  if (requirements.length === 0) return null;

  return (
    <div className="flex flex-wrap items-center justify-between gap-3">
      <h2>Xác nhận yêu cầu</h2>
      <div className="grid gap-1 sm:justify-items-end">
        <p role="status" className="font-semibold tabular-nums">
          Đã xác nhận {confirmed}/{requirements.length}
        </p>
        <div aria-hidden="true" className="flex w-72 max-w-full gap-1">
          {requirements.map((r) => (
            <span key={r.id} className={`h-2 flex-1 rounded-full ${r.confirmed ? 'bg-success' : 'bg-line'}`} />
          ))}
        </div>
      </div>
    </div>
  );
}
