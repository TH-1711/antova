import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { saveBlob } from '@/lib/saveBlob';
import { useAction } from '@/lib/useAction';

type Props = {
  fileName: string;
  label: string;
  /** Máy chủ cố ý trả file dạng đính kèm, và cần token, nên tải bằng blob thay vì liên kết thẳng. */
  load: () => Promise<Blob>;
};

export function DownloadButton({ fileName, label, load }: Props) {
  const { pending, error, run } = useAction();
  return (
    <div className="grid justify-items-start gap-1">
      <Button
        aria-label={`Tải về ${fileName}`}
        className="text-left wrap-anywhere"
        busy={pending}
        busyLabel="Đang tải…"
        onClick={() => void run(async () => saveBlob(await load(), fileName))}
      >
        {label}
      </Button>
      {error && <Alert>{error}</Alert>}
    </div>
  );
}
