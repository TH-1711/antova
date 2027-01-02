import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { approvalsApi, type DossierLock } from '@/lib/approvalsApi';
import type { Bid } from '@/lib/bids';
import { archiveName } from '@/lib/dossierGates';
import { saveBlob } from '@/lib/saveBlob';
import { useAction } from '@/lib/useAction';

type Props = {
  bid: Bid;
  /** Lần khóa đang có hiệu lực, bỏ trống thì chưa tải được. */
  lock?: DossierLock;
  /** Đã đọc xong lịch sử khóa, nên biết chắc hồ sơ có đang khóa không. */
  loaded: boolean;
  /** Tải hỏng thì đọc lại dữ liệu, vì hồ sơ có thể đã được mở khóa. */
  onFailed: () => void;
};

export function DownloadSection({ bid, lock, loaded, onFailed }: Props) {
  const { pending, error, run } = useAction();

  async function download(version: number) {
    if (pending) return;
    const save = async () => saveBlob(await approvalsApi.archive(bid.id), archiveName(bid.tender.code, version));
    if (!(await run(save))) onFailed();
  }

  return (
    <div className="border-line grid justify-items-start gap-3 border-t pt-3">
      {error && <Alert>{error}</Alert>}
      <Button
        variant={lock ? 'primary' : 'secondary'}
        aria-disabled={pending}
        className="aria-disabled:opacity-60"
        disabled={!lock}
        onClick={() => lock && void download(lock.version)}
      >
        {pending ? 'Đang tải bộ hồ sơ…' : 'Tải bộ hồ sơ'}
      </Button>
      {loaded && !lock && <p className="text-muted">Khóa bộ hồ sơ rồi mới tải được.</p>}
    </div>
  );
}
