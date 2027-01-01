import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { useAction } from '@/lib/useAction';
import { downloadPackage } from './downloadPackage';

type Props = {
  bidId: string;
  allowed: boolean;
  /** Tải hỏng thì đọc lại dữ liệu, vì có thể tài liệu đã đổi. */
  onFailed: () => void;
};

export function DownloadSection({ bidId, allowed, onFailed }: Props) {
  const { pending, error, run } = useAction();

  async function download() {
    if (pending) return;
    if (!(await run(() => downloadPackage(bidId)))) onFailed();
  }

  return (
    <div className="border-line grid justify-items-start gap-3 border-t pt-3">
      {error && <Alert>{error}</Alert>}
      <Button
        variant={allowed ? 'primary' : 'secondary'}
        aria-disabled={pending}
        className="aria-disabled:opacity-60"
        disabled={!allowed}
        onClick={() => void download()}
      >
        {pending ? 'Đang tạo bộ hồ sơ…' : 'Tải bộ hồ sơ'}
      </Button>
      {!allowed && <p className="text-muted">Khóa bộ hồ sơ rồi mới tải được.</p>}
    </div>
  );
}
