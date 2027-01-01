import { Link } from 'react-router';
import { GuardTag } from '@/components/GuardTag';
import { RequirementIcon } from '@/components/RequirementIcon';
import { Tag } from '@/components/Tag';
import type { Requirement } from '@/lib/api';
import { readableCondition } from '@/lib/format';

/** Một yêu cầu gọn như một phiếu trong bộ hồ sơ. Bấm để xem câu trích và trang gốc. */
export function RequirementSheet({ requirement: r }: { requirement: Requirement }) {
  const fatal = /gây loại/i.test(r.severity);
  return (
    <li className="min-w-0">
      <Link
        to={{ search: `?r=${r.id}` }}
        className={`bg-surface border-line hover:border-primary rounded-control flex h-full items-start gap-3 border border-l-4 p-3 ${fatal ? 'border-l-danger' : 'border-l-primary'}`}
      >
        <RequirementIcon name={r.name} severity={r.severity} />
        <span className="min-w-0 flex-1">
          <span className="block font-semibold wrap-break-word">{r.name}</span>
          <span className="block wrap-break-word">{readableCondition(r.condition)}</span>
          <span className="mt-1 flex flex-wrap items-center gap-2">
            <Tag tone={fatal ? 'danger' : 'neutral'}>{r.severity}</Tag>
            {r.edited && <Tag tone="info">Đã sửa</Tag>}
            {!r.guardPassed && <GuardTag />}
            <span className="text-primary text-sm font-semibold">Trang {r.page}</span>
          </span>
        </span>
      </Link>
    </li>
  );
}
