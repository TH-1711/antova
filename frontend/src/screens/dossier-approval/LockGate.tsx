import { useRef, useState, type RefObject } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import type { DossierLock, Seal } from '@/lib/approvalsApi';
import type { Bid } from '@/lib/bids';
import { openLock } from '@/lib/dossierGates';
import { formatDateTime } from '@/lib/format';
import { useSession } from '@/lib/session';
import { DownloadSection } from './DownloadSection';
import { LockHistory } from './LockHistory';
import { SealControls } from './SealControls';
import type { ApprovalData } from './useApprovalData';
import { UnlockForm } from './UnlockForm';

type Props = { bid: Bid; data: ApprovalData; onChanged: () => void };

/** Lời cảnh báo và focus sau khi khóa hay mở. Giữ ở LockGate để không mất khi phần bên dưới dựng lại. */
function useLockFeedback(onChanged: () => void) {
  // Lời cảnh báo máy chủ trả về lúc vừa khóa.
  const [seal, setSeal] = useState<Seal>();
  // Khóa hoặc mở xong thì nút vừa bấm biến mất, nên chuyển focus tới trạng thái của cổng.
  const status = useRef<HTMLDivElement>(null);
  const moveFocus = () => status.current?.focus();

  function sealed(result: Seal) {
    setSeal(result);
    moveFocus();
  }

  function unlocked() {
    moveFocus();
    onChanged();
  }

  return { seal, status, sealed, unlocked };
}

export function LockGate({ bid, data, onChanged }: Props) {
  const history = data.locks.data ?? [];
  const open = openLock(history);
  const { seal, status, sealed, unlocked } = useLockFeedback(onChanged);

  return (
    <Panel title="Cổng 4: Duyệt cả bộ và khóa">
      <div className="grid gap-3">
        <LoadState data={data} locked={open !== undefined} />
        {data.locks.data && (
          <>
            <LockStatus ref={status} lock={open} />
            {open ? (
              <Sealed bid={bid} lock={open} seal={seal} onChanged={onChanged} onUnlocked={unlocked} />
            ) : (
              <Unsealed bid={bid} review={data.review.data} onSealed={sealed} onChanged={onChanged} />
            )}
          </>
        )}
        {/* Khóa hay mở khóa thì bỏ lời báo lỗi tải của trạng thái trước. */}
        <DownloadSection
          key={open?.id}
          bid={bid}
          lock={open}
          loaded={data.locks.data !== undefined}
          onFailed={onChanged}
        />
        <LockHistory locks={history} />
      </div>
    </Panel>
  );
}

/** Đang khóa thì chỉ cần lịch sử khóa; chưa khóa mới cần thêm bản nháp và lượt duyệt. */
function LoadState({ data, locked }: { data: ApprovalData; locked: boolean }) {
  const { locks, review, reviewError } = data;
  const error = locks.error || (locked ? '' : reviewError);
  if (error) return <Alert action={<Button onClick={data.reload}>Tải lại</Button>}>{error}</Alert>;
  if (locks.data && (locked || review.data)) return null;
  return (
    <p role="status" className="text-muted">
      Đang kiểm tra điều kiện khóa…
    </p>
  );
}

type UnsealedProps = {
  bid: Bid;
  review: ApprovalData['review']['data'];
  onSealed: (seal: Seal) => void;
  onChanged: () => void;
};

/** Thiếu lượt duyệt thì chưa biết khóa được không, nên không hiện nút. */
function Unsealed({ bid, review, onSealed, onChanged }: UnsealedProps) {
  if (!review?.approvals) return null;
  const { drafts, approvals, items } = review;
  const data = { bid, drafts, approvals, items };
  return <SealControls {...data} onSealed={onSealed} onChanged={onChanged} />;
}

function LockStatus({ lock, ref }: { lock?: DossierLock; ref: RefObject<HTMLDivElement | null> }) {
  return (
    <div ref={ref} tabIndex={-1}>
      <div role="status">
        <Tag tone={lock ? 'success' : 'warning'}>{lock ? 'Đã khóa' : 'Chưa khóa'}</Tag>
      </div>
    </div>
  );
}

type SealedProps = { bid: Bid; lock: DossierLock; seal?: Seal; onChanged: () => void; onUnlocked: () => void };

function Sealed({ bid, lock, seal, onChanged, onUnlocked }: SealedProps) {
  const admin = useSession()?.user.role === 'ADMIN';
  const warnings = seal?.lock.id === lock.id ? seal.warnings : [];

  return (
    <>
      <p className="text-muted">
        Phiên bản {lock.version}, khóa lúc {formatDateTime(lock.lockedAt)}.
      </p>
      {warnings.map((warning) => (
        <p key={warning} className="text-warning font-semibold">
          {warning}
        </p>
      ))}
      {admin ? (
        <UnlockForm key={lock.id} bidId={bid.id} lockId={lock.id} onUnlocked={onUnlocked} onFailed={onChanged} />
      ) : (
        <p className="text-muted">Chỉ quản trị viên của công ty mở khóa được.</p>
      )}
    </>
  );
}
