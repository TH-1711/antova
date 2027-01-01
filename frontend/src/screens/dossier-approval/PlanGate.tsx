import { useRef } from 'react';
import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { DRAFT_SECTIONS, planFingerprint } from '@/lib/approvalRules';
import { approvalsApi } from '@/lib/approvals';
import type { Bid } from '@/lib/bids';
import { formatDateTime } from '@/lib/format';
import { useAction } from '@/lib/useAction';
import { GateTag } from './GateTag';
import { planGate, unmetOf } from './gates';
import type { SavedScore } from '@/lib/dossiersApi';
import type { ApprovalData } from './useApprovalData';

export function PlanGate({ bid, data }: { bid: Bid; data: ApprovalData }) {
  const error = data.score.error ?? data.approvals.error;
  const ready = data.score.data !== undefined && data.approvals.data !== undefined;

  return (
    <Panel title="Cổng 2: Duyệt đội agent">
      <div className="grid gap-3">
        <div>
          <p>AI sẽ soạn {DRAFT_SECTIONS.length} mục:</p>
          <ul className="list-disc pl-5">
            {DRAFT_SECTIONS.map((s) => (
              <li key={s.kind}>{s.title}</li>
            ))}
          </ul>
        </div>
        {error && <Alert action={<Button onClick={data.reload}>Tải lại</Button>}>{error}</Alert>}
        {!ready && !error && (
          <p role="status" className="text-muted">
            Đang tải kết quả chấm…
          </p>
        )}
        {ready && <PlanStatus bid={bid} data={data} />}
      </div>
    </Panel>
  );
}

function UnmetCount({ unmet, score, tenderId }: { unmet: string[] | null; score: SavedScore | null; tenderId: string }) {
  if (unmet === null) {
    return (
      <p>
        {score?.stale
          ? 'Yêu cầu đã được trích lại sau lần chấm, nên điểm đã cũ.'
          : 'Hồ sơ chưa được chấm, nên chưa biết còn yêu cầu nào chưa đạt.'}{' '}
        <Link to={`/tenders/${tenderId}/dossier`} className="text-primary inline-flex min-h-11 items-center underline">
          Chấm ở Bảng hồ sơ
        </Link>
      </p>
    );
  }
  if (unmet.length === 0) return <p>Bộ chấm không thấy yêu cầu nào chưa đạt.</p>;
  return <p className="font-semibold">Còn {unmet.length} yêu cầu chưa đạt.</p>;
}

/** Chỉ hiện khi đã tải xong kết quả chấm và lượt duyệt. */
function PlanStatus({ bid, data }: { bid: Bid; data: ApprovalData }) {
  const { pending, error, run } = useAction();
  // Duyệt xong thì nút biến mất, nên chuyển focus tới trạng thái của cổng.
  const status = useRef<HTMLDivElement>(null);
  const score = data.score.data ?? null;
  const approvals = data.approvals.data ?? {};
  const unmet = unmetOf(score);
  const state = planGate(approvals, score);

  async function approve() {
    const done = await run(() => approvalsApi.approve(bid.id, 2, planFingerprint(unmet)));
    status.current?.focus();
    if (done) data.approvals.reload();
  }

  return (
    <>
      <UnmetCount unmet={unmet} score={score} tenderId={bid.tender.id} />
      {!bid.dossierLocked && (
        <div ref={status} tabIndex={-1}>
          <GateTag state={state} />
        </div>
      )}
      {!bid.dossierLocked && state === 'APPROVED' && approvals[2] && (
        <p className="text-muted">Duyệt thử lúc {formatDateTime(approvals[2].approvedAt)}.</p>
      )}
      {!bid.dossierLocked && state === 'STALE' && (
        <p className="text-danger">Danh sách yêu cầu chưa đạt đã đổi. Xem lại rồi duyệt lại.</p>
      )}
      {error && <Alert>{error}</Alert>}
      {!bid.dossierLocked && state !== 'APPROVED' && (
        <div>
          <Button variant="primary" busy={pending} onClick={() => void approve()}>
            Duyệt đội agent
          </Button>
        </div>
      )}
    </>
  );
}
