import { aiHubApi } from '@/lib/aiHub';
import { approvalsApi } from '@/lib/approvals';
import { dossiersApi } from '@/lib/dossiersApi';
import { useQuery } from '@/lib/useQuery';
import { useRuns } from '@/lib/useRuns';

/** Dữ liệu của ba cổng. Mỗi nguồn tải và báo lỗi riêng, để một chỗ hỏng không che cả màn. */
export function useApprovalData(bidId: string) {
  const drafts = useRuns(bidId, (signal) => aiHubApi.drafts(bidId, signal));
  const files = useQuery(bidId, (signal) => dossiersApi.files(bidId, signal));
  const score = useQuery(bidId, (signal) => dossiersApi.savedScore(bidId, signal));
  const approvals = useQuery(bidId, () => approvalsApi.list(bidId));

  function reload() {
    drafts.reload();
    files.reload();
    score.reload();
    approvals.reload();
  }

  return { drafts, files, score, approvals, reload };
}

export type ApprovalData = ReturnType<typeof useApprovalData>;
