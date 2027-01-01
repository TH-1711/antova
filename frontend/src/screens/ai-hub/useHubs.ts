import { aiHubApi, type Draft } from '@/lib/aiHub';
import { bidApi, type Bid } from '@/lib/bids';
import { isClosed } from '@/lib/format';
import { useQuery } from '@/lib/useQuery';

/** Một Hub là một gói đang theo, kèm các bản nháp của đội agent. */
export type Hub = { bid: Bid; drafts: Draft[] };

/** Gói còn mở đứng trước, trong đó gói đóng sớm nhất ở trên. */
const byDeadline = (a: Bid, b: Bid) =>
  Number(isClosed(a.tender.closingAt)) - Number(isClosed(b.tender.closingAt)) ||
  a.tender.closingAt.localeCompare(b.tender.closingAt);

async function loadHubs(signal: AbortSignal): Promise<Hub[]> {
  const { data } = await bidApi.list({ status: '', page: 1, perPage: 100 }, signal);
  // Chỉ gói đã quyết định tham gia và chưa có kết quả mới có Hub.
  const active = data.filter((b) => b.status === 'PREPARING' || b.status === 'SUBMITTED').sort(byDeadline);
  // Backend chưa có API gộp, nên hỏi bản nháp của từng gói.
  return Promise.all(active.map(async (bid) => ({ bid, drafts: await aiHubApi.drafts(bid.id, signal) })));
}

export function useHubs() {
  return useQuery('hubs', loadHubs);
}
