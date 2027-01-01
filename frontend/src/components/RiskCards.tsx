import { Icon } from '@/components/Icon';
import type { RiskWarning } from '@/lib/risks';

const SEVERITIES = {
  HIGH: { label: 'Cao', icon: 'alert', chip: 'bg-danger/10 text-danger' },
  MEDIUM: { label: 'Trung bình', icon: 'clock', chip: 'bg-warning/10 text-warning' },
  LOW: { label: 'Thấp', icon: 'help', chip: 'bg-canvas text-muted' },
} as const;

/** Một dòng cho mỗi cảnh báo, bấm mở để xem ca cũ và căn cứ. */
function RiskRow({ warning: w }: { warning: RiskWarning }) {
  const { label, icon, chip } = SEVERITIES[w.severity];
  return (
    <li>
      <details className="group">
        <summary className="hover:bg-wash flex min-h-11 cursor-pointer flex-wrap items-center gap-3 px-2 py-2">
          <span className={`flex w-32 items-center gap-2 rounded-full px-3 py-0.5 text-sm font-semibold ${chip}`}>
            <Icon name={icon} />
            {label}
          </span>
          <span className="min-w-0 flex-1 basis-52 font-semibold wrap-break-word">{w.title}</span>
          <span className="text-muted text-sm">Trang {w.page}</span>
          <span className="text-primary text-sm font-semibold group-open:hidden">Xem chi tiết</span>
          <span className="text-primary hidden text-sm font-semibold group-open:inline">Thu gọn</span>
        </summary>
        <dl className="bg-canvas rounded-control m-2 grid gap-3 p-4 md:grid-cols-3">
          <div>
            <dt className="text-muted text-sm">Cần kiểm tra</dt>
            <dd>{w.detail}</dd>
          </div>
          <div>
            <dt className="text-muted text-sm">Ca từng trượt</dt>
            <dd>{w.lossCaseTitle}</dd>
          </div>
          <div>
            <dt className="text-muted text-sm">Câu trích trong HSMT, trang {w.page}</dt>
            <dd className="italic">“{w.quote}”</dd>
          </div>
        </dl>
      </details>
    </li>
  );
}

export function RiskCards({ warnings }: { warnings: RiskWarning[] }) {
  return (
    <ul aria-label="Cảnh báo rủi ro" className="divide-line border-line grid divide-y border-t">
      {warnings.map((warning) => (
        <RiskRow key={warning.id} warning={warning} />
      ))}
    </ul>
  );
}
