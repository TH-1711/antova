import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { BID_STATUS, bidApi } from '@/lib/bids';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';

/** Đưa gói vào Quản lý dự thầu, hoặc cho biết gói đang ở bước nào. */
export function BidAction({ tenderId }: { tenderId: string }) {
  const { data, error, reload } = useQuery(tenderId, (signal) => bidApi.ofTender(tenderId, signal));
  const { pending, error: saveError, run } = useAction();
  const bid = data?.[0];

  async function save() {
    if (await run(() => bidApi.create(tenderId))) reload();
  }

  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) return null;
  if (bid) {
    return (
      <p className="flex flex-wrap items-center gap-3">
        <Tag tone={BID_STATUS[bid.status].tone}>{BID_STATUS[bid.status].label}</Tag>
        <Link to={`/ai-hub?bid=${bid.id}`} className="text-primary inline-flex min-h-11 items-center font-semibold hover:underline">
          Soạn hồ sơ
        </Link>
      </p>
    );
  }
  return (
    <div className="grid gap-2">
      <Button busy={pending} busyLabel="Đang thêm…" onClick={() => void save()}>
        Thêm vào dự thầu
      </Button>
      {saveError && <Alert>{saveError}</Alert>}
    </div>
  );
}
