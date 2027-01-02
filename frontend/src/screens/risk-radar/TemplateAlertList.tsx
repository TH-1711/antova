import { SourceLink } from '@/components/SourceLink';
import { Tag } from '@/components/Tag';
import { conditionLabel, type AlertRequirement, type TemplateAlert } from '@/lib/templates';

const STATUSES = {
  khong_dat: { label: 'Không đạt', tone: 'danger', icon: 'alert' },
  chua_ro: { label: 'Chưa rõ', tone: 'warning', icon: 'help' },
} as const;

function Requirement({ requirement: r, tenderId }: { requirement: AlertRequirement; tenderId: string }) {
  const { label, tone } = STATUSES[r.status];
  return (
    <li className="grid min-w-0 gap-1">
      <div className="flex flex-wrap items-center gap-3">
        <span className="min-w-0 font-semibold wrap-anywhere">{r.name}</span>
        <Tag tone={tone}>{label}</Tag>
        {r.severity === 'gay_loai' && <Tag tone="danger">Gây loại</Tag>}
      </div>
      <p className="wrap-anywhere">{r.reason}</p>
      <p className="text-muted italic wrap-anywhere">“{r.quote}”</p>
      <p>
        <SourceLink to={`/tenders/${tenderId}/requirements?r=${encodeURIComponent(r.id)}`}>
          Xem yêu cầu, trang {r.page}
        </SourceLink>
      </p>
    </li>
  );
}

/** Một dòng cho mỗi mẫu báo lỗi, bấm mở để xem từng yêu cầu và câu trích. */
function AlertRow({ alert, tenderId }: { alert: TemplateAlert; tenderId: string }) {
  const { label, tone, icon } = STATUSES[alert.status];
  return (
    <li className="min-w-0">
      <details className="group">
        <summary className="hover:bg-wash flex min-h-11 cursor-pointer flex-wrap items-center gap-3 px-2 py-2">
          <Tag tone={tone} icon={icon}>
            {label}
          </Tag>
          <span className="min-w-0 flex-1 basis-52 font-semibold wrap-anywhere">{alert.title}</span>
          <span className="text-muted text-sm">{alert.requirements.length} yêu cầu</span>
          <span className="text-primary text-sm font-semibold group-open:hidden">Xem chi tiết</span>
          <span className="text-primary hidden text-sm font-semibold group-open:inline">Thu gọn</span>
        </summary>
        <div className="bg-canvas rounded-control m-2 grid gap-3 p-4">
          <p className="text-muted text-sm wrap-anywhere">
            {conditionLabel(alert)} · Từ ca “{alert.lossCaseTitle}”
          </p>
          <ul className="grid gap-4">
            {alert.requirements.map((r) => (
              <Requirement key={r.id} requirement={r} tenderId={tenderId} />
            ))}
          </ul>
        </div>
      </details>
    </li>
  );
}

export function TemplateAlertList({ alerts, tenderId }: { alerts: TemplateAlert[]; tenderId: string }) {
  return (
    <ul aria-label="Cảnh báo từ mẫu đã duyệt" className="divide-line border-line grid divide-y border-t">
      {alerts.map((a) => (
        <AlertRow key={a.templateId} alert={a} tenderId={tenderId} />
      ))}
    </ul>
  );
}
