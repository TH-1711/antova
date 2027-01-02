import { useLocation } from 'react-router';
import { bidApi } from '@/lib/bids';
import { loadInbox } from '@/lib/inbox';
import { useQuery } from '@/lib/useQuery';

const countBids = async (status: string, signal: AbortSignal) =>
  (await bidApi.list({ status, page: 1, perPage: 1 }, signal)).meta.total;

async function load(signal: AbortSignal) {
  const [saved, preparing, inbox] = await Promise.all([
    countBids('SAVED', signal),
    countBids('PREPARING', signal),
    loadInbox(signal),
  ]);
  const counts: Record<string, number> = { '/tenders': saved, '/bids': preparing, '/ai-hub': inbox.stuckHubs };
  return { counts, alerts: inbox.items };
}

/** Số đếm trên menu và danh sách cảnh báo. Tải lại mỗi lần đổi trang; lỗi thì để trống, không chặn màn hình. */
export function useShellData() {
  const { pathname } = useLocation();
  const { data } = useQuery(`shell|${pathname}`, load);
  return { counts: data?.counts ?? {}, alerts: data?.alerts ?? [] };
}
