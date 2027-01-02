import type { Column } from '@/components/DataTable';
import { Icon } from '@/components/Icon';
import { Tag } from '@/components/Tag';
import type { EarlyAlert } from '@/lib/earlyAlerts';
import { formatMoney } from '@/lib/format';
import { sourceLinkOf } from './earlyAlertParams';

/** yyyy-mm-dd thành "Tháng m/yyyy", không đổi qua múi giờ. */
function monthOf(date: string) {
  const [year, month] = date.split('-');
  return `Tháng ${Number(month)}/${year}`;
}

/** Link ra trang nguồn bên ngoài, cùng dáng với SourceLink. */
function ExternalSource({ url, name }: { url: string | null; name: string }) {
  const href = sourceLinkOf(url);
  if (!href) return null;
  return (
    <a
      href={href}
      target="_blank"
      rel="noreferrer"
      className="text-primary relative inline-flex min-h-11 min-w-11 items-center gap-1 font-semibold whitespace-nowrap underline"
    >
      <Icon name="book" />
      Xem nguồn
      <span className="sr-only"> của kế hoạch {name}</span>
    </a>
  );
}

function Plan({ alert }: { alert: EarlyAlert }) {
  return (
    <>
      <span className="font-semibold wrap-anywhere">{alert.name}</span>
      <span className="text-muted block text-xs wrap-anywhere">
        {alert.planCode} · {alert.investor}
      </span>
      <span className="text-muted block text-xs">
        {alert.category} · {alert.province}
      </span>
      {alert.sample && <Tag tone="warning">Dữ liệu mẫu</Tag>}
      <div>
        <ExternalSource url={alert.sourceUrl} name={alert.name} />
      </div>
    </>
  );
}

function Preparations({ items }: { items: EarlyAlert['preparations'] }) {
  if (items.length === 0) return <span className="text-muted">Chưa có gợi ý cho lĩnh vực này</span>;
  return (
    <>
      <ul className="list-disc pl-4 text-sm">
        {items.map((p) => (
          <li key={p.task} className="wrap-anywhere">
            {p.task}
          </li>
        ))}
      </ul>
      {items.some((p) => p.sample) && <Tag tone="warning">Gợi ý mẫu</Tag>}
    </>
  );
}

export const COLUMNS: Column<EarlyAlert>[] = [
  { key: 'name', header: 'Kế hoạch', cell: (a) => <Plan alert={a} /> },
  { key: 'month', align: 'center', header: 'Dự kiến mời thầu', cell: (a) => monthOf(a.expectedMonth) },
  { key: 'price', header: 'Giá dự kiến', align: 'right', cell: (a) => formatMoney(a.estimatedPrice) },
  { key: 'prepare', align: 'center', header: 'Nên chuẩn bị', cell: (a) => <Preparations items={a.preparations} /> },
];
