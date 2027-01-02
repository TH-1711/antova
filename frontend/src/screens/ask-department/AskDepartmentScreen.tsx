import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { BackLink } from '@/components/BackLink';
import { Button } from '@/components/Button';
import { PageHeader } from '@/components/PageHeader';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { agentApi } from '@/lib/agentApi';
import { bidApi } from '@/lib/bids';
import { useQuery } from '@/lib/useQuery';
import { Conversation } from './Conversation';

async function loadChoices(signal: AbortSignal) {
  const [agents, bids] = await Promise.all([
    agentApi.list(signal),
    bidApi.list({ status: '', page: 1, perPage: 100 }, signal),
  ]);
  return { agents: agents.filter((a) => a.enabled && a.departmentActive), bids: bids.data };
}

function Content() {
  const [params, setParams] = useSearchParams();
  const { data, error, reload } = useQuery('ask-choices', loadChoices);
  if (error) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải danh sách phòng…
      </p>
    );
  }
  const agent = data.agents.find((a) => a.departmentId === params.get('dept')) ?? data.agents[0];
  if (!agent) return <Panel>Chưa có agent nào đang bật.</Panel>;
  const bidId = data.bids.find((b) => b.id === params.get('bid'))?.id ?? null;
  const choose = (dept: string, bid: string) => setParams({ dept, ...(bid && { bid }) });

  return (
    <>
      <Panel>
        <div className="grid gap-3 sm:grid-cols-2">
          <SelectField
            label="Hỏi phòng"
            value={agent.departmentId}
            onChange={(e) => choose(e.target.value, bidId ?? '')}
            options={data.agents.map((a) => ({ value: a.departmentId, label: a.departmentName }))}
          />
          <SelectField
            label="Kèm gói thầu"
            value={bidId ?? ''}
            onChange={(e) => choose(agent.departmentId, e.target.value)}
            options={[
              { value: '', label: 'Không kèm' },
              ...data.bids.map((b) => ({ value: b.id, label: `${b.tender.code}: ${b.tender.name}` })),
            ]}
          />
        </div>
      </Panel>
      <Conversation key={agent.departmentId} departmentId={agent.departmentId} bidId={bidId} />
    </>
  );
}

export function AskDepartmentScreen() {
  return (
    <>
      <BackLink to="/ai-hub">AI Hub</BackLink>
      <PageHeader
        title="Hỏi phòng ban"
        description="Agent của phòng chỉ trả lời từ tài liệu phòng đó chia sẻ. Câu bạn hỏi chỉ bạn xem được."
      />
      <Content />
    </>
  );
}
