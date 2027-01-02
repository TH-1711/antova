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
      {bid && <Gates bid={bid} onBidChanged={reload} />}
    </>
  );
}

function Gates({ bid, onBidChanged }: { bid: Bid; onBidChanged: () => void }) {
  const data = useApprovalData(bid.id);

  // Khóa hay mở khóa đổi cả trạng thái của gói lẫn dữ liệu các cổng.
  function reloadAll() {
    onBidChanged();
    data.reload();
  }

  const shared = { ...data, reload: reloadAll };
  return (
    <>
      <PlanGate bid={bid} data={shared} />
      <DocumentsGate bid={bid} data={shared} />
      <AttachmentsPanel bid={bid} data={shared} />
      <LockGate bid={bid} data={shared} onChanged={reloadAll} />
    </>
  );
}
