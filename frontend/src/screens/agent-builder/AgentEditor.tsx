import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import type { Agent } from '@/lib/agentApi';
import type { Option } from '@/lib/agentHub';
import { GearPanel } from './GearPanel';
import { ProfilePanel } from './ProfilePanel';
import { useAgentForm } from './useAgentForm';
import { WorkflowPanel } from './WorkflowPanel';

type Props = { agent: Agent; owners: Option[]; onSaved: () => void };

export function AgentEditor({ agent, owners, onSaved }: Props) {
  const form = useAgentForm(agent, onSaved);
  return (
    <form onSubmit={(e) => void form.onSubmit(e)} className="grid gap-4">
      {!agent.editable && <p className="text-muted">Bạn chỉ xem được cấu hình của phòng này.</p>}
      <fieldset
        disabled={!agent.editable}
        className="grid min-w-0 items-start gap-4 lg:grid-cols-[18rem_minmax(0,1fr)_18rem]"
      >
        <ProfilePanel form={form} owners={owners} />
        <WorkflowPanel form={form} />
        <GearPanel form={form} />
      </fieldset>
      {form.error && <Alert>{form.error}</Alert>}
      {agent.editable && (
        <div className="flex flex-wrap items-center justify-end gap-3">
          <p role="status" className="text-success font-semibold">
            {form.saved ? 'Đã lưu.' : ''}
          </p>
          <Button type="submit" variant="primary" busy={form.pending}>
            Lưu agent
          </Button>
        </div>
      )}
    </form>
  );
}
