import { Panel } from '@/components/Panel';
import { TextAreaField } from '@/components/TextAreaField';
import { AGENT_TOOLS, DATA_SCOPES } from '@/lib/agentHub';
import { CheckList } from './CheckList';
import type { AgentDraft } from './useAgentDraft';

/** Cột phải: tool, dữ liệu được đọc và quy định riêng. */
export function GearPanel({ form }: { form: AgentDraft }) {
  const { draft, set, toggle, fields } = form;
  return (
    <Panel title="Đồ nghề">
      <div className="grid gap-3">
        <CheckList legend="Tool" options={AGENT_TOOLS} selected={draft.tools} onToggle={(v) => toggle('tools', v)} />
        <CheckList
          legend="Dữ liệu được đọc"
          options={DATA_SCOPES}
          selected={draft.dataScopes}
          onToggle={(v) => toggle('dataScopes', v)}
        />
        <TextAreaField
          label="Quy định riêng"
          rows={5}
          maxLength={4000}
          value={draft.rules}
          error={fields.rules}
          onChange={(e) => set({ rules: e.target.value })}
        />
        <p className="rounded-control bg-canvas text-muted px-3 py-2">
          Luôn bật, không sửa được: không bịa bằng chứng, không nêu giá, không tự duyệt.
        </p>
      </div>
    </Panel>
  );
}
