import { useRef } from 'react';
import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { approvalsApi, type Approval } from '@/lib/approvalsApi';
import type { Bid } from '@/lib/bids';
import { gateState, sectionsFor } from '@/lib/dossierGates';
import type { SavedScore } from '@/lib/dossiersApi';
import { formatDateTime } from '@/lib/format';
import { useSession } from '@/lib/session';
import { useAction } from '@/lib/useAction';
import { GateTag } from './GateTag';
import type { ApprovalData } from './useApprovalData';

export function PlanGate({ bid, data }: { bid: Bid; data: ApprovalData }) {
  const { review, reviewError, score } = data;
  const approvals = review.data?.approvals;
  const error = reviewError || score.error;
  const sections = sectionsFor([], review.data?.items);

  return (
    <Panel title="Cổng 2: Duyệt kế hoạch soạn">
      <div className="grid gap-3">
        <div>
          <p>AI sẽ soạn {sections.length} mục:</p>
          <ul className="list-disc pl-5">
            {sections.map((s) => (
              <li key={s.itemId ?? s.kind}>{s.title}</li>
            ))}
          </ul>
        </div>
        {error && <Alert action={<Button onClick={data.reload}>Tải lại</Button>}>{error}</Alert>}
        {/* Điểm chỉ để tham khảo: máy chủ tự tính lúc duyệt, nên hỏng hay chậm vẫn duyệt được. */}
        {score.data !== undefined && <UnmetCount score={score.data} tenderId={bid.tender.id} />}
        {!approvals && !reviewError && (
          <p role="status" className="text-muted">
            Đang tải lượt duyệt…
          </p>
        )}
        {approvals && <PlanStatus bid={bid} approvals={approvals} onChanged={data.reload} />}
      </div>
    </Panel>
  );
}

/** score là null khi hồ sơ chưa được chấm. */
function UnmetCount({ score, tenderId }: { score: SavedScore | null; tenderId: string }) {
  if (!score || score.stale) {
    return (
      <p>
        {score
          ? 'Yêu cầu đã được trích lại sau lần chấm, nên điểm đã cũ.'
          : 'Hồ sơ chưa được chấm, nên chưa biết còn yêu cầu nào chưa đạt.'}{' '}
        <Link to={`/tenders/${tenderId}/dossier`} className="text-primary inline-flex min-h-11 items-center underline">
          Chấm ở Bảng hồ sơ
        </Link>
      </p>
    );
  }
  const unmet = score.results.filter((r) => r.status !== 'dat').length;
  if (unmet === 0) return <p>Bộ chấm không thấy yêu cầu nào chưa đạt.</p>;
  return <p className="font-semibold">Còn {unmet} yêu cầu chưa đạt.</p>;
}

type StatusProps = { bid: Bid; approvals: Approval[]; onChanged: () => void };

function PlanStatus({ bid, approvals, onChanged }: StatusProps) {
  const { pending, error, run } = useAction();
  // Duyệt xong thì nút biến mất, nên chuyển focus tới trạng thái của cổng.
  const status = useRef<HTMLDivElement>(null);
  const state = gateState(approvals, 2);
  const approved = approvals.find((a) => a.gate === 2 && a.valid);

  async function approve() {
    if (await run(() => approvalsApi.approve(bid.id, 2))) status.current?.focus();
    // Lỗi cũng đọc lại, vì hồ sơ có thể đã đổi hoặc bị khóa ở nơi khác.
    onChanged();
  }

  return (
    <>
      <div ref={status} tabIndex={-1}>
        <GateTag state={state} />
      </div>
      {approved && <p className="text-muted">Duyệt lúc {formatDateTime(approved.approvedAt)}.</p>}
      {state === 'STALE' && (
        <p className="text-danger">HSMT, yêu cầu hoặc danh sách chưa đạt đã đổi. Xem lại rồi duyệt lại.</p>
      )}
      {error && <Alert>{error}</Alert>}
      <PlanAction
        done={state === 'APPROVED'}
        locked={bid.lockReason === 'LOCKED'}
        pending={pending}
        onApprove={() => void approve()}
      />
    </>
  );
}

type ActionProps = { done: boolean; locked: boolean; pending: boolean; onApprove: () => void };

/** Nút duyệt, hoặc lý do chưa bấm được. */
function PlanAction({ done, locked, pending, onApprove }: ActionProps) {
  const admin = useSession()?.user.role === 'ADMIN';
  if (!admin) return <p className="text-muted">Chỉ quản trị viên của công ty duyệt được kế hoạch soạn.</p>;
  if (done) return null;
  if (locked) return <p className="text-muted">Hồ sơ đang được khóa. Mở khóa rồi mới duyệt được.</p>;
  return (
    <div>
      <Button variant="primary" busy={pending} onClick={onApprove}>
        Duyệt kế hoạch soạn
      </Button>
    </div>
  );
}
