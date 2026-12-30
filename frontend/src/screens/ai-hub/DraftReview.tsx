import { useState } from 'react';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { TextAreaField } from '@/components/TextAreaField';
import { aiHubApi, type Draft } from '@/lib/aiHub';
import { useAction } from '@/lib/useAction';

const REVIEWS = {
  WAITING: { label: 'Chờ bạn duyệt', tone: 'warning' },
  APPROVED: { label: 'Đã duyệt', tone: 'success' },
  REJECTED: { label: 'Cần sửa', tone: 'danger' },
} as const;

type Props = { draft: Draft; title: string; onReviewed: () => void };

export function DraftReview({ draft, title, onReviewed }: Props) {
  const [note, setNote] = useState(draft.reviewNote ?? '');
  const { pending, error, run } = useAction();
  const { label, tone } = REVIEWS[draft.review];

  async function review(approved: boolean) {
    if (await run(() => aiHubApi.reviewDraft(draft.id, { approved, note }))) onReviewed();
  }

  return (
    <div role="group" aria-label={`Duyệt ${title}`} className="border-line mt-4 grid gap-3 border-t pt-4">
      <div role="status">
        <Tag tone={tone}>{label}</Tag>
      </div>
      {error && <Alert>{error}</Alert>}
      <TextAreaField label="Ghi chú duyệt" rows={2} maxLength={1000} value={note} onChange={(e) => setNote(e.target.value)} />
      <div className="flex flex-wrap gap-3">
        <Button variant="primary" disabled={pending} onClick={() => void review(true)}>
          Duyệt bản nháp
        </Button>
        <Button disabled={pending} onClick={() => void review(false)}>
          Đánh dấu cần sửa
        </Button>
      </div>
    </div>
  );
}
