import { Link, useNavigate } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Tag } from '@/components/Tag';
import { BID_STATUS, bidApi, type Bid } from '@/lib/bids';
import { noGoApi } from '@/lib/matching';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';

function BidState({ bid }: { bid: Bid }) {
  return (
    <p className="flex flex-wrap items-center gap-3">
      <Tag tone={BID_STATUS[bid.status].tone}>{BID_STATUS[bid.status].label}</Tag>
      <Link to={`/ai-hub?bid=${bid.id}`} className="text-primary inline-flex min-h-11 items-center font-semibold hover:underline">
        Soạn hồ sơ
      </Link>
    </p>
  );
}

type ChoiceProps = { noGo: boolean; pending: boolean; onGo: () => void; onNoGo: (value: boolean) => void };

/** GO đưa gói vào dự thầu. NO GO mới là dữ liệu mẫu và đổi lại được. */
function Choice({ noGo, pending, onGo, onNoGo }: ChoiceProps) {
  if (noGo) {
    return (
      <div className="flex flex-wrap items-center gap-3">
        <Tag tone="danger">NO GO</Tag>
        <Tag tone="warning">Dữ liệu mẫu</Tag>
        <Button onClick={() => onNoGo(false)}>Bỏ NO GO</Button>
      </div>
    );
  }
  return (
    <div className="flex flex-wrap gap-3">
      <Button variant="primary" busy={pending} busyLabel="Đang xử lý…" onClick={onGo}>
        GO: Thêm vào dự thầu
      </Button>
      <Button disabled={pending} onClick={() => onNoGo(true)}>
        NO GO: Bỏ qua gói
      </Button>
    </div>
  );
}

/** Quyết định GO hay NO GO, hoặc cho biết gói đang ở bước dự thầu nào. */
export function BidAction({ tenderId }: { tenderId: string }) {
  const { data, error, reload } = useQuery(tenderId, async (signal) => {
    const [bids, noGo] = await Promise.all([bidApi.ofTender(tenderId, signal), noGoApi.has(tenderId)]);
    return { bid: bids[0], noGo };
  });
  const { pending, error: saveError, run } = useAction();
  const navigate = useNavigate();

  /** GO là bắt đầu làm hồ sơ, nên chuyển sang đang soạn rồi mở hồ sơ. */
  async function go() {
    const opened = await run(async () => {
      const bid = await bidApi.create(tenderId);
      await bidApi.move(bid.id, 'PREPARING');
    });
    if (opened) await navigate(`/tenders/${tenderId}/dossier`);
    // Gói có thể đã vào dự thầu dù bước sau lỗi, nên tải lại để hiện đúng.
    else reload();
  }

  async function setNoGo(value: boolean) {
    if (await run(() => noGoApi.set(tenderId, value))) reload();
  }

  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) return null;
  return (
    <div className="grid gap-2">
      {data.bid ? (
        <BidState bid={data.bid} />
      ) : (
        <Choice noGo={data.noGo} pending={pending} onGo={() => void go()} onNoGo={(value) => void setNoGo(value)} />
      )}
      {saveError && <Alert>{saveError}</Alert>}
    </div>
  );
}
