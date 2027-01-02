import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { DraftReview, ReviewState, type ReviewDoubt } from '@/components/DraftReview';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { SourceList } from '@/components/SourceList';
import { aiHubApi, type Draft } from '@/lib/aiHub';
import type { Approval } from '@/lib/approvalsApi';
import { draftState } from '@/lib/dossierGates';
import { useSession } from '@/lib/session';
import { hubLink } from '@/lib/hubs';

type Props = {
  title: string;
  /** Các bản nháp của mục này, mới nhất ở trên. */
  drafts: readonly Draft[];
  /** Bỏ trống khi chưa đọc được lượt duyệt. */
  approvals?: readonly Approval[];
  bidId: string;
  /** Hồ sơ đang khóa thì chỉ xem. */
  locked: boolean;
  onReviewed: () => void;
};

export function DocumentReview({ title, drafts, approvals, bidId, locked, onReviewed }: Props) {
  // Lần soạn lại đang chạy hoặc lỗi thì vẫn duyệt được bản xong gần nhất.
  const ready = drafts.find((d) => d.status === 'DONE');

  return (
    <section aria-label={title} className="border-line grid gap-3 border-t pt-4 first:border-t-0 first:pt-0">
      <h3 className="text-base font-semibold">{title}</h3>
      <LatestRun latest={drafts[0]} />
      {!ready && <NoDraft bidId={bidId} locked={locked} />}
      {ready && <DraftContent draft={ready} />}
      {ready && (
        <Decision draft={ready} title={title} approvals={approvals} locked={locked} onReviewed={onReviewed} />
      )}
    </section>
  );
}

type DecisionProps = Pick<Props, 'title' | 'approvals' | 'locked' | 'onReviewed'> & { draft: Draft };

/** Bản đã bấm duyệt chỉ là "Đã phê duyệt" khi máy chủ còn lượt duyệt hiệu lực. */
function doubtOf(draft: Draft, locked: boolean, approvals?: readonly Approval[]): ReviewDoubt | undefined {
  if (draft.review !== 'APPROVED') return undefined;
  if (!approvals) {
    return { label: 'Chưa kiểm được lượt duyệt', tone: 'warning', note: 'Chưa đọc được lượt duyệt từ máy chủ.' };
  }
  if (draftState(draft, approvals) !== 'STALE') return undefined;
  const next = locked ? 'Mở khóa rồi mới phê duyệt lại được.' : 'Xem lại rồi phê duyệt lại.';
  const note = `Máy chủ chưa có lượt duyệt còn hiệu lực cho bản này. ${next}`;
  return { label: 'Cần duyệt lại', tone: 'danger', note };
}

function Decision({ draft, title, approvals, locked, onReviewed }: DecisionProps) {
  const canReview = useSession()?.user.role === 'ADMIN';
  const doubt = doubtOf(draft, locked, approvals);

  if (locked) {
    return (
      <div className="grid justify-items-start gap-2">
        <ReviewState draft={draft} doubt={doubt} />
      </div>
    );
  }
  return (
    <DraftReview
      key={draft.id}
      draft={draft}
      doubt={doubt}
      canReview={canReview}
      title={title}
      onReview={(approved, note) => aiHubApi.reviewDraft(draft.id, { approved, note })}
      onReviewed={onReviewed}
    />
  );
}

function NoDraft({ bidId, locked }: { bidId: string; locked: boolean }) {
  if (locked) return <EmptyState title="Chưa có bản nháp" />;
  return (
    <EmptyState
      title="Chưa có bản nháp"
      description="Mục này nhận kết quả khi task ở AI Hub được duyệt."
      action={<LinkButton to={hubLink(bidId)}>Soạn ở AI Hub</LinkButton>}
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
