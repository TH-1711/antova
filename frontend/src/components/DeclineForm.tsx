import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextAreaField } from '@/components/TextAreaField';
import { decisionApi } from '@/lib/decisions';
import { useSubmit } from '@/lib/useSubmit';

type Props = { tenderId: string; onSaved: () => void; onCancel: () => void };

/** Hỏi lý do trước khi ghi NO GO. Để trống vẫn ghi được, và sau đó vẫn bỏ NO GO được. */
export function DeclineForm({ tenderId, onSaved, onCancel }: Props) {
  const { pending, error, fields, onSubmit } = useSubmit(async (form) => {
    await decisionApi.decline(tenderId, String(form.get('reason')));
    onSaved();
  });

  return (
    <form onSubmit={onSubmit} aria-label="Không tham gia gói này" className="grid w-full max-w-prose gap-3">
      {error && <Alert>{error}</Alert>}
      <TextAreaField
        label="Vì sao không tham gia?"
        name="reason"
        maxLength={1000}
        autoFocus
        hint="Viết tự do, ví dụ “Xa quá, đội đang ở miền Trung”. AI đọc câu này để xếp gói tương tự thấp hơn. Để trống cũng được."
        error={fields.reason}
      />
      <div className="flex flex-wrap gap-3">
        <Button type="submit" variant="primary" busy={pending} busyLabel="Đang lưu…">
          Ghi NO GO
        </Button>
        <Button onClick={onCancel}>Quay lại</Button>
      </div>
    </form>
  );
}
