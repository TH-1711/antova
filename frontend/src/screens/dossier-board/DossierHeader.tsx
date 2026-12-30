import { Icon, type IconName } from '@/components/Icon';
import { PageHeader } from '@/components/PageHeader';
import type { Tender } from '@/lib/api';
import type { Conclusion } from '@/lib/dossiers';
import { daysLeft } from '@/lib/format';

const TONES = {
  danger: { card: 'border-danger/30 bg-danger/5', badge: 'bg-danger/10 text-danger', text: 'text-danger' },
  warning: { card: 'border-warning/30 bg-warning/5', badge: 'bg-warning/10 text-warning', text: 'text-warning' },
  success: { card: 'border-success/30 bg-success/5', badge: 'bg-success/10 text-success', text: 'text-success' },
  primary: { card: 'border-primary/30 bg-wash', badge: 'bg-surface text-primary', text: 'text-primary' },
};

const CONCLUSIONS: Record<Conclusion, { label: string; tone: keyof typeof TONES; icon: IconName }> = {
  chua_nop_duoc: { label: 'Chưa nộp được', tone: 'danger', icon: 'alert' },
  can_bo_sung: { label: 'Cần bổ sung', tone: 'warning', icon: 'file' },
  san_sang_duyet: { label: 'Sẵn sàng duyệt', tone: 'success', icon: 'check' },
  cho_xac_nhan: { label: 'Chờ bạn xác nhận', tone: 'primary', icon: 'clipboard' },
};

type CardProps = { icon: IconName; tone: keyof typeof TONES; label: string; value: string; note?: string };

function StatCard({ icon, tone, label, value, note }: CardProps) {
  return (
    <div className={`rounded-panel flex items-center gap-3 border p-3 shadow-sm sm:pr-5 ${TONES[tone].card}`}>
      <span className={`rounded-control grid size-11 shrink-0 place-items-center ${TONES[tone].badge}`}>
        <Icon name={icon} />
      </span>
      <div>
        <p className="text-muted text-sm">{label}</p>
        <p className={`text-xl font-bold ${TONES[tone].text}`}>{value}</p>
        {note && <p className="text-muted text-sm">{note}</p>}
      </div>
    </div>
  );
}

type Props = { tender?: Tender; conclusion: Conclusion | null };

/** Đầu trang: mã gói, kết luận cả hồ sơ và hạn đóng thầu. conclusion là null khi chưa có gì để chấm. */
export function DossierHeader({ tender, conclusion }: Props) {
  const result = conclusion && CONCLUSIONS[conclusion];
  return (
    <div className="border-ink border-b-3 pb-3">
      <PageHeader
        code={tender?.code}
        title="Bảng hồ sơ"
        action={
          <div className="grid w-full gap-3 sm:flex sm:w-auto sm:items-stretch">
            {result && (
              <div role="status" className="grid">
                <StatCard
                  icon={result.icon}
                  tone={result.tone}
                  label="Kết luận hồ sơ"
                  value={result.label}
                  note="Kết quả chấm là dữ liệu mẫu"
                />
              </div>
            )}
            {tender && (
              <StatCard icon="calendar" tone="warning" label="Hạn đóng thầu" value={daysLeft(tender.closingAt)} />
            )}
          </div>
        }
      />
    </div>
  );
}
