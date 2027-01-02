import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { hubApi } from '@/lib/hubs';
import { useQuery } from '@/lib/useQuery';
import { FactsStep } from './FactsStep';
import { ReviewStep } from './ReviewStep';
import { TeamStep } from './TeamStep';

/** Gói đang soạn và chưa có Hub. */
function useCandidates() {
  return useQuery('hub-candidates', async (signal) => {
    const page = await hubApi.list(1, signal, 100);
    return page.data.filter((h) => !h.created && h.bid.status === 'PREPARING').map((h) => h.bid);
  });
}

function PickTeam() {
  const [params, setParams] = useSearchParams();
  const { data, error, reload } = useCandidates();

  if (error && !data) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải gói thầu…
      </p>
    );
  }
  const bid = data.find((b) => b.id === params.get('bid')) ?? data[0];
  if (!bid) {
    return (
      <Panel>
        <EmptyState
          title="Không còn gói nào cần tạo Hub"
          description="Mỗi gói đang soạn đã có Hub."
          action={<LinkButton to="/ai-hub">Về danh sách Hub</LinkButton>}
        />
      </Panel>
    );
  }
  return (
    <>
      <Panel title="1. Gói thầu">
        <SelectField
          label="Gói đang soạn"
          value={bid.id}
          onChange={(e) => setParams({ bid: e.target.value })}
          options={data.map((b) => ({ value: b.id, label: `${b.tender.code}: ${b.tender.name}` }))}
        />
      </Panel>
      <TeamStep key={bid.id} bidId={bid.id} />
    </>
  );
}

/** Bước 1 và 2 tạo Hub. Bước số liệu và gửi dùng cho gói đã có Hub, mở lại được bằng link. */
function Step() {
  const [params] = useSearchParams();
  const bidId = params.get('bid');
  const step = params.get('step');
  if (bidId && step === 'facts') return <FactsStep key={bidId} bidId={bidId} />;
  if (bidId && step === 'review') return <ReviewStep key={bidId} bidId={bidId} />;
  return <PickTeam />;
}

export function HubSetupScreen() {
  return (
    <>
      <BackLink to="/ai-hub">Danh sách Hub</BackLink>
      <PageHeader title="Tạo Hub" description="Chọn đội agent cho gói. Cấu hình được chép riêng cho gói này." />
      <Step />
    </>
  );
}
