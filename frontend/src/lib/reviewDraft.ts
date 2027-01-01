import { aiHubApi, type Draft } from '@/lib/aiHub';
import { approvalsApi } from '@/lib/approvals';

/** Duyệt hoặc trả lại một bản nháp. Đổi lượt duyệt thì bỏ lượt khóa cổng 4, để khóa cũ không sống lại. */
export async function reviewDraft({ id, bidId }: Draft, body: { approved: boolean; note: string }) {
  await aiHubApi.reviewDraft(id, body);
  try {
    if ((await approvalsApi.list(bidId))[4]) await approvalsApi.revoke(bidId, 4);
  } catch (cause) {
    throw new Error('Đã lưu lượt duyệt bản nháp, nhưng chưa bỏ được lượt khóa cổng 4. Vào màn Duyệt hồ sơ để mở khóa.', {
      cause,
    });
  }
}
