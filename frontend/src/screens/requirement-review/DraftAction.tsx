import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Icon } from '@/components/Icon';
import { LinkButton } from '@/components/LinkButton';
import { bidApi } from '@/lib/bids';
import { useQuery } from '@/lib/useQuery';
import { hubLink } from '@/lib/hubs';

/** Sang AI Hub đúng gói này. Gói chưa vào dự thầu thì AI Hub sẽ mở gói khác, nên đưa về trang gói trước. */
export function DraftAction({ tenderId }: { tenderId: string }) {
  const { data, error, reload } = useQuery(tenderId, (signal) => bidApi.ofTender(tenderId, signal));
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted">
        Đang tải gói dự thầu…
      </p>
    );
  }
  const bid = data[0];
  return (
    <LinkButton to={bid ? hubLink(bid.id) : `/tenders/${tenderId}`} variant="primary">
      {bid ? 'Soạn hồ sơ dự thầu' : 'Đến trang gói để thêm vào dự thầu'}
      <Icon name="next" />
    </LinkButton>
  );
}
