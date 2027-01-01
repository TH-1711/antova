import { Link } from 'react-router';
import { Icon } from '@/components/Icon';
import { Tag } from '@/components/Tag';
import type { Requirement } from '@/lib/api';

type Props = { requirements: Requirement[]; selectedId: string; onPick: () => void };

/** Danh sách thu gọn các yêu cầu còn lại, bấm để chuyển sang xét. */
export function OtherRequirements({ requirements, selectedId, onPick }: Props) {
  const others = requirements.filter((r) => r.id !== selectedId);
  if (others.length === 0) return null;
  return (
    <div className="mt-2 grid grid-cols-1 gap-2">
      <h3 className="text-muted text-sm font-semibold">Các yêu cầu khác</h3>
      <ul className="grid max-h-72 grid-cols-1 gap-2 overflow-y-auto p-1">
        {others.map((r) => (
          <li key={r.id}>
            <Link
              to={{ search: `?r=${r.id}` }}
              replace
              onClick={onPick}
              className="rounded-control border-line hover:border-primary flex min-h-11 items-center justify-between gap-3 border px-3 py-2"
            >
              <span className="min-w-0 wrap-break-word">
                {r.name} {!r.guardPassed && <Tag tone="danger">Không đạt cổng</Tag>}
              </span>
              <span className={`flex shrink-0 items-center gap-1 tabular-nums ${r.confirmed ? 'text-success font-semibold' : 'text-muted'}`}>
                {r.confirmed ? <Icon name="check" /> : <span aria-hidden="true">○</span>}
                <span className="sr-only">{r.confirmed ? 'Đã xác nhận,' : 'Chưa xác nhận,'}</span>
                tr. {r.page}
              </span>
            </Link>
          </li>
        ))}
      </ul>
    </div>
  );
}
