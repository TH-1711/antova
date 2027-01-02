import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { LinkButton } from '@/components/LinkButton';
import { NoGoState } from '@/components/NoGoState';
import { Tag } from '@/components/Tag';
import { BID_STATUS, bidApi, type Bid } from '@/lib/bids';
import { decisionApi } from '@/lib/decisions';
import { useQuery } from '@/lib/useQuery';

function Joined({ bid }: { bid: Bid }) {
  return (
    <p className="flex flex-wrap items-center gap-3">
      <Tag tone={BID_STATUS[bid.status].tone}>{BID_STATUS[bid.status].label}</Tag>
      <LinkButton to={`/bids/${bid.id}`}>Mở trong Quản lý dự thầu</LinkButton>
    </p>
  );
}

/** Gói đã tham gia thì mở workspace, chưa thì mời đánh giá rồi quyết định. */
export function BidAction({ tenderId }: { tenderId: string }) {
  const { data, error, reload } = useQuery(tenderId, async (signal) => {
    const [bids, noGo] = await Promise.all([bidApi.ofTender(tenderId, signal), decisionApi.noGoOf(tenderId, signal)]);
    return { bid: bids[0], noGo };
  });

  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted">
        Đang tải quyết định…
      </p>
    );
  }
  if (data.bid && data.bid.status !== 'SAVED') return <Joined bid={data.bid} />;
  if (data.noGo) return <NoGoState decision={data.noGo} onChanged={reload} />;
  // Chưa quyết định tham gia thì chưa soạn hồ sơ, việc tiếp theo là đánh giá.
  return (
    <LinkButton to={`/tenders/${tenderId}/assessment`} variant="primary">
      Đánh giá và quyết định
    </LinkButton>
  );
}
