import { useParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { PageHeader } from '@/components/PageHeader';
import { TenderBrief } from '@/components/TenderBrief';
import { bidApi, type Bid } from '@/lib/bids';
import { useQuery } from '@/lib/useQuery';
import { AttachmentsPanel } from './AttachmentsPanel';
import { DocumentsGate } from './DocumentsGate';
import { LockGate } from './LockGate';
import { PlanGate } from './PlanGate';
import { useApprovalData } from './useApprovalData';

export function DossierApprovalScreen() {
  const { bidId = '' } = useParams();
  // Đổi hồ sơ thì dựng lại, để không còn dữ liệu của hồ sơ trước.
  return <Approval key={bidId} bidId={bidId} />;
}

function Approval({ bidId }: { bidId: string }) {
  const { data: bid, error, reload } = useQuery(bidId, (signal) => bidApi.get(bidId, signal));

  return (
    <>
      {bid && <BackLink to={`/tenders/${bid.tender.id}/dossier`}>Bảng hồ sơ</BackLink>}
      <div>
        <PageHeader title="Duyệt hồ sơ" code={bid?.tender.code} />
        {bid && (
          <TenderBrief name={bid.tender.name} investor={bid.tender.investor} price={bid.tender.estimatedPrice} />
        )}
      </div>
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!bid && !error && (
        <p role="status" className="text-muted py-12 text-center">
          Đang tải hồ sơ…
        </p>
      )}
      {bid && <Gates bid={bid} />}
    </>
  );
}

function Gates({ bid }: { bid: Bid }) {
  const data = useApprovalData(bid.id);
  return (
    <>
      <p className="text-warning font-semibold">
        Cổng 2 và 4 đang chạy thử: lượt duyệt chỉ lưu trên trình duyệt này, máy chủ chưa ghi nhận.
      </p>
      <PlanGate bid={bid} data={data} />
      <DocumentsGate bid={bid} data={data} />
      <AttachmentsPanel bid={bid} data={data} />
      <LockGate bid={bid} data={data} />
    </>
  );
}
