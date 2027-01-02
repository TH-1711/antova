import type { Option } from '@/lib/agentHub';
import { GearPanel } from './GearPanel';
import { ProfilePanel } from './ProfilePanel';
import type { AgentDraft } from './useAgentDraft';
import { WorkflowPanel } from './WorkflowPanel';

type Props = { form: AgentDraft; owners: Option[]; ownerLabel: string; disabled?: boolean };

/** Ba cột cấu hình của một agent: hồ sơ, các bước làm, đồ nghề. */
export function AgentFields({ form, owners, ownerLabel, disabled }: Props) {
  return (
    <fieldset
      disabled={disabled}
      className="grid min-w-0 items-start gap-4 lg:grid-cols-[18rem_minmax(0,1fr)_18rem]"
    >
      <ProfilePanel form={form} owners={owners} ownerLabel={ownerLabel} />
      <WorkflowPanel form={form} />
      <GearPanel form={form} />
    </fieldset>
  );
}
