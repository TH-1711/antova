import { useNavigate } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import type { Agent } from '@/lib/agentApi';
import { departmentApi, type Member } from '@/lib/departments';
import { hubApi, hubLink, type TeamTemplate } from '@/lib/hubs';
import { useAction } from '@/lib/useAction';
import { useQuery } from '@/lib/useQuery';
import { AgentRow } from './AgentRow';
import { useTeamDraft } from './useTeamDraft';

type FormProps = { bidId: string; agents: Agent[]; templates: TeamTemplate[]; people: Member[] };

function TeamForm({ bidId, agents, templates, people }: FormProps) {
  const team = useTeamDraft(agents, templates);
  const navigate = useNavigate();
  const { pending, error, run } = useAction();
  const create = () =>
    void run(async () => {
      await hubApi.create({ bidId, agents: team.members() });
      await navigate(hubLink(bidId, { tab: 'team' }));
    });
  return (
    <>
      <Panel title="2. Đội agent" action={<LinkButton to="/departments">Thêm phòng ban</LinkButton>}>
        <div className="grid gap-3">
          <div className="max-w-sm">
            <SelectField
              label="Mẫu đội"
              value={team.template}
              onChange={(e) => team.chooseTemplate(e.target.value)}
              options={templates.map((t) => ({ value: t.code, label: t.label }))}
            />
          </div>
          <ul className="divide-line grid divide-y">
            {agents.map((agent) => (
              <AgentRow key={agent.departmentId} agent={agent} team={team} people={people} />
            ))}
          </ul>
        </div>
      </Panel>
      {error && <Alert>{error}</Alert>}
      <div className="flex flex-wrap items-center justify-end gap-3">
        <p className="text-muted">{team.selected.length} agent trong đội</p>
        <Button variant="primary" busy={pending} disabled={team.selected.length === 0} onClick={create}>
          Tạo Hub
        </Button>
      </div>
    </>
  );
}

export function TeamStep({ bidId }: { bidId: string }) {
  const { data, error, reload } = useQuery(`hub-setup:${bidId}`, async (signal) => {
    const [hub, templates, people] = await Promise.all([
      hubApi.get(bidId, signal),
      hubApi.templates(signal),
      departmentApi.members(signal),
    ]);
    return { agents: hub.members.map((m) => m.agent), templates, people };
  });
  if (error && !data) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải đội agent…
      </p>
    );
  }
  return <TeamForm bidId={bidId} {...data} />;
}
