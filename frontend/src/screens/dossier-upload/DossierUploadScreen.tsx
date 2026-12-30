import { useParams } from 'react-router';
import { BackLink } from '@/components/BackLink';
import { PageHeader } from '@/components/PageHeader';
import { StatCard } from '@/components/StatCard';
import { TenderBrief } from '@/components/TenderBrief';
import { api } from '@/lib/api';
import { daysLeft, formatClosing } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';
import { FilesPanel } from './FilesPanel';
import { RequiredPanel } from './RequiredPanel';

export function DossierUploadScreen() {
  const { tenderId = '' } = useParams();
  // Đổi gói thầu thì dựng lại, để không còn file đã chọn cho gói trước.
  return <Upload key={tenderId} tenderId={tenderId} />;
}

function Upload({ tenderId }: { tenderId: string }) {
  // Để hiện mã gói và hạn đóng thầu. Tải lỗi thì bỏ các dòng đó, vẫn chọn file được.
  const { data: tender } = useQuery(tenderId, (signal) => api.tender(tenderId, signal));

  return (
    <>
      <BackLink to={`/tenders/${tenderId}/dossier`}>Bảng hồ sơ</BackLink>
      <div className="border-ink border-b-3 pb-3">
        <PageHeader
          code={tender?.code}
          title="Tải hồ sơ lên"
          action={
            tender && (
              <StatCard
                icon="calendar"
                tone="warning"
                label="Đóng thầu"
                value={daysLeft(tender.closingAt)}
                note={formatClosing(tender.closingAt)}
              />
            )
          }
        />
        {tender && <TenderBrief name={tender.name} investor={tender.investor} price={tender.estimatedPrice} />}
      </div>
      <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-5">
        <div className="min-w-0 lg:col-span-3">
          <FilesPanel tenderId={tenderId} />
        </div>
        <div className="min-w-0 lg:col-span-2">
          <RequiredPanel tenderId={tenderId} />
        </div>
      </div>
    </>
  );
}
