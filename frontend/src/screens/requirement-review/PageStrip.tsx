import { Link } from 'react-router';
import { Icon } from '@/components/Icon';
import type { Requirement } from '@/lib/api';

type Props = { requirements: Requirement[]; page: number };

/** Các trang HSMT có yêu cầu. Chọn trang là xét yêu cầu chưa xác nhận đầu tiên của trang đó. */
export function PageStrip({ requirements, page: current }: Props) {
  const pages = [...new Set(requirements.map((r) => r.page))].sort((a, b) => a - b);
  return (
    <nav aria-label="Trang có yêu cầu" className="min-w-0">
      <ul className="flex gap-2 overflow-x-auto p-1 xl:flex-col xl:items-center">
        {pages.map((page) => {
          const own = requirements.filter((r) => r.page === page);
          const open = own.find((r) => !r.confirmed);
          return (
            <li key={page} className="shrink-0">
              <Link
                to={{ search: `?r=${(open ?? own[0])?.id}` }}
                replace
                aria-current={page === current ? 'true' : undefined}
                className="rounded-control border-line bg-surface text-muted hover:border-primary aria-[current=true]:border-primary aria-[current=true]:bg-wash aria-[current=true]:text-primary flex h-20 w-16 flex-col lg:h-12 xl:h-20 items-center justify-center gap-1 border text-sm tabular-nums aria-[current=true]:border-2 aria-[current=true]:font-bold"
              >
                tr. {page}
                {!open && (
                  <span className="text-success">
                    <Icon name="check" />
                    <span className="sr-only">đã xác nhận hết</span>
                  </span>
                )}
              </Link>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
