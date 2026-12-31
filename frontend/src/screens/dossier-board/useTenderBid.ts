import { bidApi } from '@/lib/bids';
import { useQuery } from '@/lib/useQuery';

/** Lượt dự thầu của gói. bid là undefined khi đang tải hoặc công ty chưa theo gói này. */
export function useTenderBid(tenderId: string) {
  const { data, error, reload } = useQuery(tenderId, (signal) => bidApi.ofTender(tenderId, signal));
  return { bid: data?.[0], loaded: data !== undefined, error, reload };
}
