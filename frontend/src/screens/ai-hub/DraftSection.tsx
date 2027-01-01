import { AiModeTag } from '@/components/AiModeTag';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { DraftReview } from '@/components/DraftReview';
import { EmptyState } from '@/components/EmptyState';
import { Panel } from '@/components/Panel';
import { SourceList } from '@/components/SourceList';
import type { Draft } from '@/lib/aiHub';
import { reviewDraft } from '@/lib/reviewDraft';

type Props = {
  title: string;
  /** Các bản nháp của mục này, mới nhất ở trên. */
  drafts: Draft[];
  /** AI đang soạn một mục bất kỳ của gói. Mỗi gói chỉ soạn một mục một lúc. */
  locked: boolean;
  onWrite: () => void;
  onReviewed: () => void;
};

export function DraftSection({ title, drafts, locked, onWrite, onReviewed }: Props) {
  const latest = drafts[0];
  // Lần soạn lại bị lỗi thì vẫn giữ bản dùng được gần nhất trên màn hình.
  const ready = drafts.find((d) => d.status === 'DONE');
  const writing = latest?.status === 'PENDING';

  return (
    <Panel
      title={title}
      action={
        <Button busy={writing} busyLabel="AI đang soạn…" disabled={locked} aria-label={`${ready ? 'Soạn lại' : 'Soạn'} ${title}`} onClick={onWrite}>
          {ready ? 'Soạn lại' : 'Soạn mục này'}
        </Button>
      }
    >
      <div aria-live="polite" className="grid gap-4">
        {latest?.status === 'FAILED' && (
          <Alert>{latest.failureReason ?? 'AI chưa soạn được mục này. Kiểm tra dịch vụ AI rồi chạy lại.'}</Alert>
        )}
        {!latest && <EmptyState title="Chưa có bản nháp" />}
        {ready && (
          <>
            <AiModeTag mode={ready.aiMode} />
            <p className="max-w-prose min-w-0 wrap-break-word whitespace-pre-wrap">{ready.content}</p>
            <SourceList sources={ready.citations} />
          </>
        )}
      </div>
      {ready && (
        <DraftReview
          key={ready.id}
          draft={ready}
          title={title}
          onReview={(approved, note) => reviewDraft(ready, { approved, note })}
          onReviewed={onReviewed}
        />
      )}
    </Panel>
  );
}
