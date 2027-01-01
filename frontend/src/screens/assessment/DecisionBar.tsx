import { useNavigate } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { LinkButton } from '@/components/LinkButton';
import { NoGoState } from '@/components/NoGoState';
import { Panel } from '@/components/Panel';
import { bidApi, type Bid } from '@/lib/bids';
import { noGoApi } from '@/lib/matching';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';

type ChoicesProps = { tenderId: string; bid?: Bid; onChanged: () => void };

/** Chưa quyết định: tham gia, để chờ, hoặc bỏ. Tham gia là chuyển gói sang Quản lý dự thầu. */
function Choices({ tenderId, bid, onChanged }: ChoicesProps) {
  const navigate = useNavigate();
  const { pending, error, run } = useAction();

  async function join() {
    const done = await run(async () => {
      const saved = bid ?? (await bidApi.create(tenderId));
      await bidApi.move(saved.id, 'PREPARING');
      await navigate(`/bids/${saved.id}`);
    });
    if (!done) onChanged();
  }

  async function act(action: () => Promise<unknown>) {
    if (await run(action)) onChanged();
  }

  // NO GO đưa gói sang nhóm bị loại, và bỏ khỏi danh sách chờ nếu đã lưu.
  const decline = () =>
    act(async () => {
      await noGoApi.set(tenderId, true);
      if (bid) await bidApi.remove(bid.id);
    });

  return (
    <div className="grid justify-items-end gap-2">
      <div className="flex flex-wrap items-start justify-end gap-2">
        {!bid && (
          <Button disabled={pending} onClick={() => void act(() => bidApi.create(tenderId))}>
            Lưu chờ quyết định
          </Button>
        )}
        <ConfirmButton
          label="Không tham gia gói này"
          question="Ghi NO GO cho gói này? Gói chuyển sang nhóm bị loại. Quyết định này mới lưu trên trình duyệt này."
          busy={pending}
          onConfirm={() => void decline()}
        >
          Không tham gia
        </ConfirmButton>
        <Button variant="primary" disabled={pending} onClick={() => void join()}>
          Tham gia thầu
        </Button>
      </div>
      {error && <Alert>{error}</Alert>}
    </div>
  );
}

type Decision = { bid?: Bid; noGo: boolean };
type OutcomeProps = { tenderId: string; closed: boolean; decision: Decision; onChanged: () => void };

/** Bên phải của khối quyết định, tùy gói đang ở bước nào. */
function Outcome({ tenderId, closed, decision: { bid, noGo }, onChanged }: OutcomeProps) {
  if (bid && bid.status !== 'SAVED') return <LinkButton to={`/bids/${bid.id}`}>Mở trong Quản lý dự thầu</LinkButton>;
  if (noGo) return <NoGoState tenderId={tenderId} onChanged={onChanged} />;
  if (closed) return <p className="text-danger font-semibold">Gói đã đóng thầu.</p>;
  return <Choices tenderId={tenderId} bid={bid} onChanged={onChanged} />;
}

export function DecisionBar({ tenderId, closed }: { tenderId: string; closed: boolean }) {
  const { data, error, reload } = useQuery(`decision|${tenderId}`, async (signal) => {
    const [bids, noGo] = await Promise.all([bidApi.ofTender(tenderId, signal), noGoApi.has(tenderId)]);
    return { bid: bids[0], noGo };
  });
  const joined = data?.bid && data.bid.status !== 'SAVED';
  return (
    <Panel>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2>Quyết định tham gia</h2>
          <p className="text-muted">
            {joined ? 'Đã quyết định tham gia gói này.' : 'Manager chịu trách nhiệm quyết định cuối cùng.'}
          </p>
        </div>
        {error && <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>}
        {data && <Outcome tenderId={tenderId} closed={closed} decision={data} onChanged={reload} />}
      </div>
    </Panel>
  );
}
