import { aiHubApi } from '@/lib/aiHub';
import { approvalsApi } from '@/lib/approvalsApi';
import { dossierItemApi } from '@/lib/dossierItems';
import { dossiersApi } from '@/lib/dossiersApi';
import { useQuery } from '@/lib/useQuery';

/**
 * Bản nháp và lượt duyệt đọc cùng một lượt, để trạng thái cổng không lệch nhau. Đang soạn thì đọc lại,
 * nên soạn xong là lượt duyệt cũng mới theo. Hỏng lượt duyệt thì vẫn giữ bản nháp để xem.
 */
async function loadReview(bidId: string, signal: AbortSignal) {
  const [drafts, items, { approvals, approvalsError }] = await Promise.all([
    aiHubApi.drafts(bidId, signal),
    dossierItemApi.list(bidId, signal),
    approvalsApi.list(bidId, signal).then(
      (list) => ({ approvals: list, approvalsError: '' }),
      (e: Error) => ({ approvals: undefined, approvalsError: e.message }),
    ),
  ]);
  return { drafts, items, approvals, approvalsError };
}

/** Dữ liệu của các cổng. Mỗi nguồn tải và báo lỗi riêng, để một chỗ hỏng không che cả màn. */
export function useApprovalData(bidId: string) {
  const review = useQuery(
    bidId,
    (signal) => loadReview(bidId, signal),
    ({ drafts }) => drafts.some((d) => d.status === 'PENDING'),
  );
  const files = useQuery(bidId, (signal) => dossiersApi.files(bidId, signal));
  const score = useQuery(bidId, (signal) => dossiersApi.savedScore(bidId, signal));
  const locks = useQuery(bidId, (signal) => approvalsApi.locks(bidId, signal));

  function reload() {
    review.reload();
    files.reload();
    score.reload();
    locks.reload();
  }

  const reviewError = review.error || review.data?.approvalsError || '';

  return { review, reviewError, files, score, locks, reload };
}

export type ApprovalData = ReturnType<typeof useApprovalData>;
