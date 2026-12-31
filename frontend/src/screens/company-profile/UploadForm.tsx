import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextField } from '@/components/TextField';
import { fileApi } from '@/lib/capabilities';
import { useSubmit } from '@/lib/useSubmit';

export function UploadForm({ onUploaded }: { onUploaded: () => void }) {
  const { pending, error, onSubmit } = useSubmit(async (form) => {
    await fileApi.upload(form);
    onUploaded();
  });

  return (
    <form onSubmit={onSubmit} className="grid gap-3">
      {error && <Alert>{error}</Alert>}
      <TextField
        label="File giấy tờ"
        name="file"
        type="file"
        accept=".pdf,.jpg,.jpeg,.png"
        hint="PDF, JPG hoặc PNG, tối đa 10 MB."
        className="min-w-0"
        required
      />
      <div>
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang tải lên…">
          Tải lên
        </Button>
      </div>
    </form>
  );
}
