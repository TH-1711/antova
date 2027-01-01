import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { TextAreaField } from '@/components/TextAreaField';
import type { Draft } from '@/lib/aiHub';
import { useAction } from '@/lib/useAction';

export const REVIEWS = {
  WAITING: { label: 'Chờ phê duyệt', tone: 'warning' },
  APPROVED: { label: 'Đã phê duyệt', tone: 'success' },
  REJECTED: { label: 'Cần chỉnh sửa', tone: 'danger' },
} as const;

type Props = {
  draft: Draft;
  title: string;
  /** Gửi lượt duyệt. Ném lỗi thì lời báo hiện tại chỗ. */
  onReview: (approved: boolean, note: string) => Promise<unknown>;
  onReviewed: () => void;
};

/** Duyệt hoặc trả lại một bản nháp, kèm ghi chú. */
export function DraftReview({ draft, title, onReview, onReviewed }: Props) {
  const [note, setNote] = useState(draft.reviewNote ?? '');
  const { pending, error, run } = useAction();
  const { label, tone } = REVIEWS[draft.review];

  async function review(approved: boolean) {
    if (pending) return;
    await run(() => onReview(approved, note));
    // Lỗi vẫn đọc lại, vì máy chủ có thể đã lưu lượt duyệt.
    onReviewed();
  }

  // aria-disabled thay cho disabled, để nút đang giữ focus không bị mất focus khi đang gửi.
  const busy = { 'aria-disabled': pending, className: 'aria-disabled:opacity-60' };

  return (
    <div role="group" aria-label={`Duyệt ${title}`} className="bg-surface border-line rounded-panel grid content-start gap-3 border p-4">
      <div role="status">
        <Tag tone={tone}>{label}</Tag>
      </div>
      {error && <Alert>{error}</Alert>}
      <TextAreaField label="Ghi chú duyệt" rows={2} maxLength={1000} value={note} onChange={(e) => setNote(e.target.value)} />
      <div className="flex flex-wrap gap-3">
        <Button variant="primary" {...busy} onClick={() => void review(true)}>
          Phê duyệt
        </Button>
        <Button {...busy} onClick={() => void review(false)}>
          Yêu cầu chỉnh sửa
        </Button>
      </div>
    </div>
  );
}
