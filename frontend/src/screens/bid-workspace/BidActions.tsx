import { useNavigate } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { Tag } from '@/components/Tag';
import { bidApi, type Bid } from '@/lib/bids';
import { useAction } from '@/lib/useAction';

type ResultProps = {
  bid: Bid;
  pending: boolean;
  onMove: (status: 'LOST' | 'SUBMITTED') => void;
};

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
export function BidActions({ bid, onChanged }: { bid: Bid; onChanged: () => void }) {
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
        <ConfirmButton
          danger={false}
          variant="primary"
          label={`Đánh dấu đã nộp ${bid.tender.name}`}
          question="Đã nộp E-HSDT trên Hệ thống mạng đấu thầu quốc gia? Gói sẽ chuyển sang Đã nộp và khóa hồ sơ."
          confirmText="Đã nộp"
          busyLabel="Đang ghi…"
          busy={pending}
          onConfirm={() => void move('SUBMITTED')}
        >
          Đánh dấu đã nộp
        </ConfirmButton>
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
