import { IconBadge } from '@/components/IconBadge';
import { Panel } from '@/components/Panel';
import { SourceLink } from '@/components/SourceLink';
import { Tag } from '@/components/Tag';
import type { CheckRow } from '@/lib/dossiers';
import { todoItems, type TodoItem } from '@/lib/scores';
import { docNames } from './docs';

/** Các phép kiểm chưa đạt, việc gây loại đứng trước. Không có việc thì ẩn cả khối. */
export function TodoPanel({ tenderId, rows }: { tenderId: string; rows: CheckRow[] }) {
  const items = todoItems(rows);
  if (items.length === 0) return null;
  return (
    <Panel
      title={`Việc cần làm trước khi nộp (${items.length})`}
      icon="list"
      tone={items.some((item) => item.fatal) ? 'danger' : 'warning'}
    >
      <ul className="grid grid-cols-1 gap-3">
        {items.map((item) => (
          <Todo key={item.requirement.id} tenderId={tenderId} item={item} />
        ))}
      </ul>
    </Panel>
  );
}

function Todo({ tenderId, item: { requirement, result, label, fatal } }: { tenderId: string; item: TodoItem }) {
  const tone = fatal ? 'danger' : 'warning';
  return (
    <li
      className={`rounded-control flex flex-wrap items-center gap-3 border p-3 ${fatal ? 'border-danger/30' : 'border-warning/30'}`}
    >
      <IconBadge name={fatal ? 'alert' : 'clock'} tone={tone} />
      <div className="min-w-0 flex-1 basis-52 text-base wrap-break-word">
        <p className="font-semibold">{requirement.name}</p>
        <p>{result.reason}</p>
        {result.missing_docs.length > 0 && <p>Thiếu giấy: {docNames(result.missing_docs)}</p>}
        <SourceLink to={`/tenders/${tenderId}/requirements?r=${requirement.id}`}>
          HSMT trang {requirement.page}
          <span className="sr-only">, {requirement.name}</span>
        </SourceLink>
      </div>
      <Tag tone={tone} icon={fatal ? 'x' : 'clock'}>
        {label}
      </Tag>
    </li>
  );
}
