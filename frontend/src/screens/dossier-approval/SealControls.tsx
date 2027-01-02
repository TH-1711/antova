import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { approvalsApi, type Approval, type Seal } from '@/lib/approvalsApi';
import type { Draft } from '@/lib/aiHub';
import type { Bid } from '@/lib/bids';
import type { DossierItem } from '@/lib/dossierItems';
import { gateState, lockBlockers, sealDossier, type GateState } from '@/lib/dossierGates';
import { useSession } from '@/lib/session';
import { useAction } from '@/lib/useAction';

type Props = {
  bid: Bid;
  drafts: Draft[];
  approvals: Approval[];
  items: DossierItem[];
  onSealed: (seal: Seal) => void;
  onChanged: () => void;
};

/** Phần cổng 4 khi hồ sơ chưa khóa. Khóa xong thì bị gỡ, nên lời báo lỗi cũ không còn. */
export function SealControls({ bid, drafts, approvals, items, onSealed, onChanged }: Props) {
  const admin = useSession()?.user.role === 'ADMIN';
  const { pending, error, run } = useAction();
  const gate4 = gateState(approvals, 4);
  const blockers = lockBlockers(drafts, approvals, items);

  async function seal() {
    if (pending) return;
    await run(async () => onSealed(await sealDossier(approvalsApi, bid.id, gate4)));
    // Lỗi cũng đọc lại: duyệt có thể đã lưu, hoặc hồ sơ đã đổi ở nơi khác.
    onChanged();
  }

  return (
    <>
      <SealNotes bid={bid} gate4={gate4} blockers={blockers} />
      {error && <Alert>{error}</Alert>}
      {admin ? (
        <div>
          <Button
            variant="primary"
            aria-disabled={pending}
            className="aria-disabled:opacity-60"
            disabled={blockers.length > 0}
            onClick={() => void seal()}
          >
            {gate4 === 'APPROVED' ? 'Khóa hồ sơ' : 'Duyệt cả bộ và khóa'}
          </Button>
        </div>
      ) : (
        <p className="text-muted">Chỉ quản trị viên của công ty duyệt và khóa được bộ hồ sơ.</p>
      )}
    </>
  );
}

function SealNotes({ bid, gate4, blockers }: { bid: Bid; gate4: GateState; blockers: string[] }) {
  return (
    <>
      {bid.lockReason === 'SUBMITTED' && (
        <p className="text-warning font-semibold">
          Gói đã nộp nên file đính kèm không đổi được. Bộ hồ sơ vẫn duyệt và khóa được.
        </p>
      )}
      {gate4 === 'STALE' && <p className="text-danger">Lượt duyệt cả bộ đã hết hiệu lực. Xem lại rồi duyệt lại.</p>}
      {gate4 === 'APPROVED' && <p className="text-muted">Cả bộ đã được duyệt nhưng chưa khóa.</p>}
      {blockers.length > 0 && (
        <div>
          <p className="font-semibold">Chưa khóa được:</p>
          <ul className="list-disc pl-5">
            {blockers.map((reason) => (
              <li key={reason}>{reason}</li>
            ))}
          </ul>
        </div>
      )}
    </>
  );
}
