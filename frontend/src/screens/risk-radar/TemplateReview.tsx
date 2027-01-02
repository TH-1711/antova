import { useState, type ReactNode } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { TextField } from '@/components/TextField';
import { templateApi, type Template } from '@/lib/templates';
import { useAction } from '@/lib/useAction';

type Props = {
  template: Template;
  onReviewed: () => void;
  /** Nút khác của mẫu, đứng cùng hàng với nút duyệt. */
  children?: ReactNode;
};

/** Duyệt, từ chối hoặc bỏ duyệt một mẫu. Chỉ dựng cho quản trị viên. */
export function TemplateReview({ template, onReviewed, children }: Props) {
  const [note, setNote] = useState('');
  const { pending, error, run } = useAction();

  async function review(approved: boolean) {
    if (pending) return;
    await run(() => templateApi.review(template.id, { approved, note }));
    // Lỗi vẫn đọc lại, vì máy chủ có thể đã lưu lượt duyệt.
    onReviewed();
  }

  // aria-disabled thay cho disabled, để nút đang giữ focus không bị mất focus khi đang gửi.
  const busy = { 'aria-disabled': pending, className: 'aria-disabled:opacity-60' };

  return (
    <div role="group" aria-label={`Duyệt ${template.title}`} className="grid gap-3">
      {error && <Alert>{error}</Alert>}
      <div className="max-w-md">
        <TextField label="Ghi chú duyệt" maxLength={500} value={note} onChange={(e) => setNote(e.target.value)} />
      </div>
      <div className="flex flex-wrap gap-3">
        {template.status !== 'APPROVED' && (
          <Button {...busy} onClick={() => void review(true)}>
            Duyệt
          </Button>
        )}
        {template.status === 'APPROVED' && (
          <Button {...busy} onClick={() => void review(false)}>
            Bỏ duyệt
          </Button>
        )}
        {template.status === 'DRAFT' && (
          <Button {...busy} onClick={() => void review(false)}>
            Từ chối
          </Button>
        )}
        {children}
      </div>
    </div>
  );
}
