import { Icon, type IconName } from '@/components/Icon';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { StatCard, type StatTone } from '@/components/StatCard';
import { TenderBrief } from '@/components/TenderBrief';
import type { Tender } from '@/lib/api';
import type { Conclusion } from '@/lib/dossiers';
import { daysLeft, formatClosing } from '@/lib/format';

const CONCLUSIONS: Record<Conclusion, { label: string; tone: StatTone; icon: IconName }> = {
  chua_nop_duoc: { label: 'Chưa nộp được', tone: 'danger', icon: 'alert' },
  can_bo_sung: { label: 'Cần bổ sung', tone: 'warning', icon: 'file' },
  san_sang_duyet: { label: 'Sẵn sàng duyệt', tone: 'success', icon: 'check' },
  cho_xac_nhan: { label: 'Chờ bạn xác nhận', tone: 'primary', icon: 'clipboard' },
};

type Props = {
  tender?: Tender;
  /** null khi chưa có gì để chấm, đang chấm hoặc chấm lỗi. */
  grade: { conclusion: Conclusion; sample: boolean } | null;
  uploadTo: string;
};

/** Đầu trang: mã gói, nút tải hồ sơ, kết luận cả hồ sơ và hạn đóng thầu. */
export function DossierHeader({ tender, grade, uploadTo }: Props) {
  const result = grade && CONCLUSIONS[grade.conclusion];
  return (
    <div className="border-ink border-b-3 pb-3">
      <PageHeader
        code={tender?.code}
        title="Bảng hồ sơ"
        action={
          <div className="grid w-full gap-3 sm:flex sm:w-auto sm:flex-wrap sm:items-stretch">
            <div className="grid sm:content-center">
              <LinkButton to={uploadTo} variant="primary">
                <Icon name="upload" />
                Tải hồ sơ lên
              </LinkButton>
            </div>
            {result && (
              <div role="status" className="grid">
                <StatCard
                  icon={result.icon}
                  tone={result.tone}
                  label="Đánh giá thử"
                  value={result.label}
                  note={grade.sample ? 'Kết quả mẫu, chỉ để tham khảo' : undefined}
                />
              </div>
            )}
            {tender && (
              <StatCard
                icon="calendar"
                tone="warning"
                label="Đóng thầu"
                value={daysLeft(tender.closingAt)}
                note={formatClosing(tender.closingAt)}
              />
            )}
          </div>
        }
      />
      {tender && <TenderBrief name={tender.name} investor={tender.investor} price={tender.estimatedPrice} />}
    </div>
  );
}
