import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { TextAreaField } from '@/components/TextAreaField';
import { TextField } from '@/components/TextField';
import { AGENT_DUTIES, AGENT_ICONS, type Option } from '@/lib/agentHub';
import { CheckList } from './CheckList';
import type { AgentDraft } from './useAgentDraft';

type Props = { form: AgentDraft; owners: Option[]; ownerLabel: string };

/** Cột trái: agent là ai, ai phụ trách, đảm nhận việc gì. */
export function ProfilePanel({ form, owners, ownerLabel }: Props) {
  const { draft, set, toggle, fields } = form;
  return (
    <Panel title="Hồ sơ agent">
      <div className="grid gap-3">
        <TextField
          label="Tên agent"
          required
          maxLength={100}
          value={draft.name}
          error={fields.name}
          onChange={(e) => set({ name: e.target.value })}
        />
        <SelectField
          label="Icon"
          options={AGENT_ICONS}
          value={draft.icon}
          onChange={(e) => set({ icon: e.target.value })}
        />
        <TextAreaField
          label="Mô tả nghiệp vụ"
          required
          rows={4}
          maxLength={1000}
          value={draft.description}
          error={fields.description}
          onChange={(e) => set({ description: e.target.value })}
        />
        <SelectField
          label={ownerLabel}
          options={owners}
          value={draft.ownerUserId ?? ''}
          onChange={(e) => set({ ownerUserId: e.target.value || null })}
        />
        <CheckList
          legend="Việc đảm nhận"
          options={AGENT_DUTIES}
          selected={draft.actions}
          onToggle={(v) => toggle('actions', v)}
        />
        <label className="flex min-h-10 items-center gap-2 font-semibold">
          <input
            type="checkbox"
            className="accent-navy size-4 shrink-0"
            checked={draft.enabled}
            onChange={(e) => set({ enabled: e.target.checked })}
          />
          Bật agent
        </label>
      </div>
    </Panel>
  );
}
