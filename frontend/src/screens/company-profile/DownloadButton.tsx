import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { fileApi } from '@/lib/capabilities';
import { useAction } from '@/lib/useAction';

/** Máy chủ cố ý trả file dạng đính kèm, và cần token, nên tải bằng blob thay vì liên kết thẳng. */
async function save(id: string, fileName: string) {
  const url = URL.createObjectURL(await fileApi.content(id));
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.click();
  // Trình duyệt cần URL còn sống lúc bắt đầu tải.
  setTimeout(() => URL.revokeObjectURL(url), 10_000);
}

type Props = { id: string; fileName: string; label: string };

export function DownloadButton({ id, fileName, label }: Props) {
  const { pending, error, run } = useAction();
  return (
    <div className="grid justify-items-start gap-1">
      <Button
        aria-label={`Tải về ${fileName}`}
        className="text-left wrap-anywhere"
        busy={pending}
        busyLabel="Đang tải…"
        onClick={() => void run(() => save(id, fileName))}
      >
        {label}
      </Button>
      {error && <Alert>{error}</Alert>}
    </div>
  );
}
