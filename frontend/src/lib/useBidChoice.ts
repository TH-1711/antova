import { useSearchParams } from 'react-router';
import { bidApi } from '@/lib/bids';
import { useQuery } from '@/lib/useQuery';

/** Gói đang dự thầu được chọn, nằm trên URL (?bid=...). Chưa chọn thì lấy gói vừa cập nhật gần nhất. */
export function useBidChoice() {
  const [params, setParams] = useSearchParams();
  const { data, error, reload } = useQuery('bids', (signal) =>
    bidApi.list({ status: '', page: 1, perPage: 100 }, signal),
  );
  // Gói còn chờ quyết định thì chưa hỏi, chưa quét.
  const bids = data?.data.filter((b) => b.status !== 'SAVED');
  const selected = bids?.find((b) => b.id === params.get('bid')) ?? bids?.[0];
  return { bids, selected, error, onReload: reload, onChoose: (id: string) => setParams({ bid: id }) };
}
