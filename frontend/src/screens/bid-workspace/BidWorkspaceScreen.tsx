import { Navigate, useNavigate, useParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { PageHeader } from '@/components/PageHeader';
import { Tag } from '@/components/Tag';
import { bidApi, type Bid } from '@/lib/bids';
import { formatMoney } from '@/lib/format';
import { companyBids } from '@/lib/opportunities';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';
import { stageOf, type Execution } from '@/lib/bidStage';
import { WorkspaceBody } from './WorkspaceBody';

type ResultProps = { bid: Bid; pending: boolean; onMove: (status: 'LOST' | 'SUBMITTED') => void };

/** Ghi gói đã trượt, và đường lùi khi ghi nhầm. */
function ResultAction({ bid, pending, onMove }: ResultProps) {
  if (bid.status === 'SUBMITTED' && bid.nextStatuses.includes('LOST')) {
    return (
      <Button disabled={pending} onClick={() => onMove('LOST')}>
        Ghi kết quả trượt
      </Button>
    );
  }
  if (bid.status === 'LOST' && bid.nextStatuses.includes('SUBMITTED')) {
    return (
      <Button disabled={pending} onClick={() => onMove('SUBMITTED')}>
        Ghi nhầm, chờ kết quả
      </Button>
    );
  }
  return null;
}

/** Việc người làm được: đánh dấu đã nộp, quay lại soạn, bỏ theo dõi, và ghi gói đã trượt để rút kinh nghiệm. */
function Actions({ bid, onChanged }: { bid: Bid; onChanged: () => void }) {
  const navigate = useNavigate();
  const { pending, error, run } = useAction();
  const move = async (status: 'SUBMITTED' | 'PREPARING' | 'LOST') => {
    if (await run(() => bidApi.move(bid.id, status))) onChanged();
  };
  const back = bid.status === 'SUBMITTED' && bid.nextStatuses.includes('PREPARING');
  return (
    <div className="flex flex-wrap items-start gap-2">
      {error && <Alert>{error}</Alert>}
      {bid.status === 'PREPARING' && bid.nextStatuses.includes('SUBMITTED') && (
        <Button disabled={pending} onClick={() => void move('SUBMITTED')}>
          Đánh dấu đã nộp
        </Button>
      )}
      {back && (
        <Button disabled={pending} onClick={() => void move('PREPARING')}>
          Quay lại đang soạn
        </Button>
      )}
      <ResultAction bid={bid} pending={pending} onMove={(status) => void move(status)} />
      {bid.dossierLocked && <Tag tone="warning">Đã khóa</Tag>}
      {bid.status === 'PREPARING' && !bid.dossierLocked && (
        <ConfirmButton
          label={`Bỏ theo dõi ${bid.tender.name}`}
          question="Bỏ theo dõi gói này? Bản nháp, câu hỏi và kết quả quét rủi ro của gói sẽ mất hẳn."
          busy={pending}
          onConfirm={() => void run(() => bidApi.remove(bid.id).then(() => navigate('/bids')))}
        >
          Bỏ theo dõi
        </ConfirmButton>
      )}
    </div>
  );
}

function Header({ row, onChanged }: { row: Execution; onChanged: () => void }) {
  const { tender } = row.bid;
  return (
    <PageHeader
      title={tender.name}
      code={`${tender.code} · ${tender.investor} · ${formatMoney(tender.estimatedPrice)}`}
      action={
        <div className="flex flex-wrap items-start gap-2">
          <Tag tone={stageOf(row).tone}>{stageOf(row).name}</Tag>
          <Actions bid={row.bid} onChanged={onChanged} />
        </div>
      }
    />
  );
}

export function BidWorkspaceScreen() {
  const { bidId = '' } = useParams();
  const { data, error, reload } = useQuery(`workspace|${bidId}`, companyBids);
  const bid = data?.find((b) => b.id === bidId);
  if (bid?.status === 'SAVED') return <Navigate to={`/tenders/${bid.tender.id}/assessment`} replace />;
  return (
    <>
      <BackLink to="/bids">Quản lý dự thầu</BackLink>
      {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
      {!data && !error && <p role="status">Đang tải gói dự thầu…</p>}
      {data && !bid && <p>Không tìm thấy gói dự thầu này.</p>}
      {bid && <WorkspaceBody key={bid.id} bid={bid} header={(row) => <Header row={row} onChanged={reload} />} />}
    </>
  );
}
