import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { Tag } from '@/components/Tag';
import { bidApi, type Bid, type BidStatus } from '@/lib/bids';

/** Chữ trên nút khi chuyển tới từng trạng thái. */
const MOVES: Record<BidStatus, string> = {
  SAVED: 'Đưa về đã lưu',
  PREPARING: 'Soạn hồ sơ',
  SUBMITTED: 'Đánh dấu đã nộp',
  WON: 'Trúng thầu',
  LOST: 'Trượt thầu',
};

/** Lùi về trạng thái trước thì chữ phải nói là lùi, không trùng với bước tiến. */
function moveLabel(from: BidStatus, to: BidStatus) {
  if (from === 'SAVED' && to === 'PREPARING') return 'Bắt đầu soạn';
  if (to === 'PREPARING') return 'Quay lại đang soạn';
  if ((from === 'WON' || from === 'LOST') && to === 'SUBMITTED') return 'Quay lại đã nộp';
  return MOVES[to];
}

type Props = { bid: Bid; busy: boolean; onChange: (action: () => Promise<unknown>) => void };

export function BidActions({ bid, busy, onChange }: Props) {
  return (
    <div className="flex flex-wrap items-start gap-2">
      {bid.nextStatuses.map((next) => (
        <Button
          key={next}
          disabled={busy}
          aria-label={`${moveLabel(bid.status, next)}: ${bid.tender.name}`}
          onClick={() => onChange(() => bidApi.move(bid.id, next))}
        >
          {moveLabel(bid.status, next)}
        </Button>
      ))}
      {bid.dossierLocked ? (
        <Tag tone="warning">Đã khóa</Tag>
      ) : (
        <ConfirmButton
          label={`Bỏ theo dõi ${bid.tender.name}`}
          question="Bỏ theo dõi gói này? Bản nháp, câu hỏi và kết quả quét rủi ro của gói sẽ mất hẳn."
          busy={busy}
          onConfirm={() => onChange(() => bidApi.remove(bid.id))}
        >
          Bỏ theo dõi
        </ConfirmButton>
      )}
    </div>
  );
}
