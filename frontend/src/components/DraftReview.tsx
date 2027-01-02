import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { TextAreaField } from '@/components/TextAreaField';
import type { Draft } from '@/lib/aiHub';
import { useAction } from '@/lib/useAction';

const REVIEWS = {
  WAITING: { label: 'Chờ phê duyệt', tone: 'warning' },
  APPROVED: { label: 'Đã phê duyệt', tone: 'success' },
  REJECTED: { label: 'Cần chỉnh sửa', tone: 'danger' },
} as const;

/** Máy chủ chưa xác nhận lượt duyệt: nhãn thay cho nhãn của bản nháp, kèm lời giải thích. */
export type ReviewDoubt = { label: string; tone: 'warning' | 'danger'; note: string };

type StateProps = {
  draft: Draft;
  /** Bỏ trống khi nhãn của bản nháp đúng. */
  doubt?: ReviewDoubt;
};

/** Nhãn lượt duyệt của một bản nháp. */
export function ReviewState({ draft, doubt }: StateProps) {
  const { label, tone } = doubt ?? REVIEWS[draft.review];
  return (
    <>
      <div role="status">
        <Tag tone={tone}>{label}</Tag>
      </div>
      {doubt && <p className={doubt.tone === 'danger' ? 'text-danger' : 'text-warning'}>{doubt.note}</p>}
    </>
  );
}

type Props = StateProps & {
  title: string;
  /** Chỉ quản trị viên duyệt được, người khác chỉ xem. */
  canReview: boolean;
  /** Gửi lượt duyệt. Ném lỗi thì lời báo hiện tại chỗ. */
  onReview: (approved: boolean, note: string) => Promise<unknown>;
  onReviewed: () => void;
};

/** Duyệt hoặc trả lại một bản nháp. Không được duyệt thì chỉ xem lượt duyệt. */
export function DraftReview(props: Props) {
  return props.canReview ? <ReviewForm {...props} /> : <ReviewStatus {...props} />;
}

function ReviewStatus({ draft, title, doubt }: Props) {
  return (
    <div role="group" aria-label={`Duyệt ${title}`} className="bg-surface border-line rounded-panel grid content-start gap-3 border p-4">
      <ReviewState draft={draft} doubt={doubt} />
      {draft.reviewNote && <p className="text-ink">Ghi chú duyệt: {draft.reviewNote}</p>}
      <p className="text-muted">Chỉ quản trị viên của công ty duyệt được bản nháp.</p>
    </div>
  );
}

function ReviewForm({ draft, title, doubt, onReview, onReviewed }: Props) {
  const [note, setNote] = useState(draft.reviewNote ?? '');
  const { pending, error, run } = useAction();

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
      <ReviewState draft={draft} doubt={doubt} />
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
