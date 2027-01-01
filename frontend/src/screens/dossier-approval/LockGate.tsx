import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { approvalsApi } from '@/lib/approvals';
import type { Bid } from '@/lib/bids';
import { formatDateTime } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { DownloadSection } from './DownloadSection';
import { GateTag } from './GateTag';
import { lockGate } from './gates';
import type { ApprovalData } from './useApprovalData';

const LOCK_LABELS = { WAITING: 'Chưa khóa', APPROVED: 'Đã khóa thử', STALE: 'Hết hiệu lực' };

export function LockGate({ bid, data }: { bid: Bid; data: ApprovalData }) {
  return (
    <Panel title="Cổng 4: Duyệt cả bộ và khóa">
      {bid.dossierLocked ? (
        <div className="grid gap-3">
          <p className="text-warning font-semibold">Hồ sơ đã khóa vì gói đã nộp. Bạn chỉ tải được bộ hồ sơ.</p>
          <DownloadSection bidId={bid.id} allowed onFailed={data.reload} />
        </div>
      ) : (
        <TrialLock bid={bid} data={data} />
      )}
    </Panel>
  );
}

function TrialLock({ bid, data }: { bid: Bid; data: ApprovalData }) {
  const { drafts, files, score, approvals } = data;
  const error = drafts.error || files.error || score.error || approvals.error;
  if (error) return <Alert action={<Button onClick={data.reload}>Tải lại</Button>}>{error}</Alert>;
  if (!drafts.loaded || !files.data || score.data === undefined || !approvals.data) {
    return (
      <p role="status" className="text-muted">
        Đang kiểm tra điều kiện khóa…
      </p>
    );
  }
  const view = lockGate({
    drafts: drafts.runs,
    files: files.data,
    score: score.data,
    approvals: approvals.data,
    dossierLocked: bid.dossierLocked,
  });

  return (
    <div className="grid gap-3">
      <LockStatus view={view} lockedAt={approvals.data[4]?.approvedAt} />
      <Blockers reasons={view.blockers} />
      <LockButton bidId={bid.id} view={view} onChanged={data.reload} />
      <DownloadSection bidId={bid.id} allowed={view.download} onFailed={data.reload} />
    </div>
  );
}

type LockView = ReturnType<typeof lockGate>;

function LockStatus({ view, lockedAt }: { view: LockView; lockedAt?: string }) {
  return (
    <>
      <GateTag state={view.lock} labels={LOCK_LABELS} />
      {view.lock === 'APPROVED' && lockedAt && <p className="text-muted">Khóa thử lúc {formatDateTime(lockedAt)}.</p>}
      {view.lock === 'STALE' && (
        <p className="text-danger">
          {view.changed
            ? 'Lượt khóa hết hiệu lực vì tài liệu đã đổi. Xem lại rồi khóa lại.'
            : 'Lượt khóa hết hiệu lực vì chưa còn đủ điều kiện.'}
        </p>
      )}
    </>
  );
}

function Blockers({ reasons }: { reasons: string[] }) {
  if (reasons.length === 0) return null;
  return (
    <div>
      <p className="font-semibold">Chưa khóa được:</p>
      <ul className="list-disc pl-5">
        {reasons.map((reason) => (
          <li key={reason}>{reason}</li>
        ))}
      </ul>
    </div>
  );
}

type LockProps = { bidId: string; view: LockView; onChanged: () => void };

function LockButton({ bidId, view, onChanged }: LockProps) {
  const { pending, error, run } = useAction();
  const locked = view.lock === 'APPROVED';

  async function act() {
    if (pending) return;
    const action = () =>
      locked ? approvalsApi.revoke(bidId, 4) : approvalsApi.approve(bidId, 4, view.fingerprint);
    if (await run(action)) onChanged();
  }

  return (
    <div className="grid justify-items-start gap-3">
      {error && <Alert>{error}</Alert>}
      <Button
        variant={locked ? 'secondary' : 'primary'}
        aria-disabled={pending}
        className="aria-disabled:opacity-60"
        disabled={!locked && view.blockers.length > 0}
        onClick={() => void act()}
      >
        {locked ? 'Mở khóa' : 'Duyệt cả bộ và khóa'}
      </Button>
    </div>
  );
}
