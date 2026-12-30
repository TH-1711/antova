import { useSearchParams } from 'react-router';
import { BID_STATUS, type BidStatus } from '@/lib/bids';

/** Trạng thái đang lọc và số trang, nằm trên URL. */
export function useBidFilters() {
  const [params, setParams] = useSearchParams();
  const raw = params.get('status') ?? '';
  const status: BidStatus | '' = raw in BID_STATUS ? (raw as BidStatus) : '';
  const page = Math.max(1, Number(params.get('page')) || 1);

  const setPage = (next: number) =>
    setParams({ ...(status ? { status } : {}), ...(next > 1 ? { page: String(next) } : {}) });

  return { status, page, setPage };
}
