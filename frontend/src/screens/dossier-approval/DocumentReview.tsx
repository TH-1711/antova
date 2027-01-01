import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { DraftReview, REVIEWS } from '@/components/DraftReview';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { SourceList } from '@/components/SourceList';
import { Tag } from '@/components/Tag';
import type { Draft } from '@/lib/aiHub';
import { reviewDraft } from '@/lib/reviewDraft';
import { useSession } from '@/lib/session';

type Props = {
  title: string;
  /** Các bản nháp của mục này, mới nhất ở trên. */
  drafts: readonly Draft[];
  bidId: string;
  /** Gói đã nộp thì chỉ xem. */
  locked: boolean;
  onReviewed: () => void;
};

export function DocumentReview({ title, drafts, bidId, locked, onReviewed }: Props) {
  // Lần soạn lại đang chạy hoặc lỗi thì vẫn duyệt được bản xong gần nhất.
  const ready = drafts.find((d) => d.status === 'DONE');
  const canReview = useSession()?.user.role === 'ADMIN';

  return (
    <section aria-label={title} className="border-line grid gap-3 border-t pt-4 first:border-t-0 first:pt-0">
      <h3 className="text-base font-semibold">{title}</h3>
      <LatestRun latest={drafts[0]} />
      {!ready && <NoDraft bidId={bidId} locked={locked} />}
      {ready && <DraftContent draft={ready} />}
      {ready && locked && (
        <div>
          <Tag tone={REVIEWS[ready.review].tone}>{REVIEWS[ready.review].label}</Tag>
        </div>
      )}
      {ready && !locked && (
        <DraftReview
          key={ready.id}
          draft={ready}
          canReview={canReview}
          title={title}
          onReview={(approved, note) => reviewDraft(ready, { approved, note })}
          onReviewed={onReviewed}
        />
      )}
    </section>
  );
}

function NoDraft({ bidId, locked }: { bidId: string; locked: boolean }) {
  if (locked) return <EmptyState title="Chưa có bản nháp" />;
  return (
    <EmptyState
      title="Chưa có bản nháp"
      description="Soạn mục này ở AI Hub rồi quay lại duyệt."
      action={<LinkButton to={`/ai-hub?bid=${encodeURIComponent(bidId)}`}>Soạn ở AI Hub</LinkButton>}
    />
  );
}

/** Lời báo khi lần soạn mới nhất chưa cho ra bản nháp. */
function LatestRun({ latest }: { latest?: Draft }) {
  if (latest?.status === 'PENDING') {
    return (
      <p role="status" className="text-warning font-semibold">
        Lần soạn mới nhất đang chạy…
      </p>
    );
  }
  if (latest?.status !== 'FAILED') return null;
  return <Alert>Lần soạn mới nhất bị lỗi. {latest.failureReason ?? 'Soạn lại ở AI Hub.'}</Alert>;
}

function DraftContent({ draft }: { draft: Draft }) {
  return (
    <>
      <AiModeTag mode={draft.aiMode} />
      <p className="max-w-prose min-w-0 wrap-break-word whitespace-pre-wrap">{draft.content}</p>
      <SourceList sources={draft.citations} />
    </>
  );
}
