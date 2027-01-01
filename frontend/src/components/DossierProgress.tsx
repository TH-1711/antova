import { progressOf, type Execution } from '@/lib/bidStage';

/** Mỗi đoạn là một mục hồ sơ đã được duyệt. */
export function DossierProgress({ row }: { row: Execution }) {
  const { done, total } = progressOf(row);
  return (
    <div className="grid w-28 gap-1">
      <span className="tabular-nums">
        {done}/{total} mục
      </span>
      <span aria-hidden className="flex gap-1">
        {Array.from({ length: total }, (_, i) => (
          <span key={i} className={`h-1.5 flex-1 rounded-full ${i < done ? 'bg-success' : 'bg-line'}`} />
        ))}
      </span>
    </div>
  );
}
