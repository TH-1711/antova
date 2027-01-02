import { Icon } from '@/components/Icon';
import { SourceList } from '@/components/SourceList';
import type { WorkPackage } from '@/lib/tasks';

const pageNote = (page: number | null) => (page ? ` (trang ${page})` : '');

function Checklist({ items }: { items: WorkPackage['checklist'] }) {
  if (items.length === 0) return null;
  return (
    <div className="grid gap-1">
      <h3 className="font-semibold">Việc cần chuẩn bị</h3>
      <ul className="grid gap-1">
        {items.map((item, i) => (
          <li key={i} className="flex gap-2">
            <span className={item.done ? 'text-success' : 'text-warning'}>
              <Icon name={item.done ? 'check' : 'clock'} />
            </span>
            <span className="min-w-0 wrap-break-word">
              <span className="sr-only">{item.done ? 'Đã có: ' : 'Còn thiếu: '}</span>
              {item.text + pageNote(item.page)}
            </span>
          </li>
        ))}
      </ul>
    </div>
  );
}

function Notes({ title, lines }: { title: string; lines: string[] }) {
  if (lines.length === 0) return null;
  return (
    <div className="rounded-control border-warning/40 bg-warning/10 grid gap-1 border px-3 py-2">
      <h3 className="text-warning font-semibold">{title}</h3>
      <ul className="grid gap-1">
        {lines.map((line, i) => (
          <li key={i} className="wrap-break-word">
            {line}
          </li>
        ))}
      </ul>
    </div>
  );
}

/** Gói việc agent chuẩn bị: checklist, chỗ còn thiếu, lưu ý và căn cứ trong HSMT. */
export function WorkPackageView({ pack }: { pack: WorkPackage }) {
  return (
    <>
      <Checklist items={pack.checklist} />
      <Notes title="Còn thiếu thông tin" lines={pack.missing.map((m) => m.question + pageNote(m.page))} />
      <Notes title="Lưu ý" lines={pack.notes} />
      <SourceList sources={pack.citations} />
    </>
  );
}
