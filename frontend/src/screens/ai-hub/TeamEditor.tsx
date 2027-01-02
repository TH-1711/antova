import { useState } from 'react';
import { AgentFields } from '@/components/agent-form/AgentFields';
import { useAgentDraft } from '@/components/agent-form/useAgentDraft';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { toSettings, type Agent, type AgentSettings } from '@/lib/agentApi';
import type { Member } from '@/lib/departments';
import { hubApi, representativeOptions } from '@/lib/hubs';
import { useSubmit } from '@/lib/useSubmit';

type Props = { bidId: string; agent: Agent; people: Member[]; admin: boolean; onSaved: () => void };

function useEditor(bidId: string, agent: Agent, onSaved: () => void) {
  const [draft, setDraft] = useState(() => toSettings(agent));
  const [saved, setSaved] = useState(false);
  const submit = useSubmit(async () => {
    await hubApi.save(bidId, agent.departmentId, draft);
    setSaved(true);
    onSaved();
  });
  const change = (next: AgentSettings) => {
    setSaved(false);
    setDraft(next);
  };
  return { ...submit, saved, form: useAgentDraft(draft, change, submit.fields) };
}

/** Cấu hình agent của một phòng trong gói này. Người đại diện sửa được, nhưng không đổi được người đại diện. */
export function TeamEditor({ bidId, agent, people, admin, onSaved }: Props) {
  const { pending, error, saved, form, onSubmit } = useEditor(bidId, agent, onSaved);
  const owners = representativeOptions(agent, form.draft.ownerUserId, people);
  return (
    <form onSubmit={(e) => void onSubmit(e)} className="grid gap-3">
      <h2>Cấu hình {agent.name} cho gói này</h2>
      {!agent.editable && <p className="text-muted">Bạn chỉ xem được cấu hình của phòng này.</p>}
      <AgentFields
        form={form}
        owners={admin ? owners : owners.filter((o) => o.value === (agent.ownerUserId ?? ''))}
        ownerLabel="Người đại diện (được duyệt và nhận mail)"
        disabled={!agent.editable}
      />
      {error && <Alert>{error}</Alert>}
      {agent.editable && (
        <div className="flex flex-wrap items-center justify-end gap-3">
          <p role="status" className="text-success font-semibold">
            {saved ? 'Đã lưu.' : ''}
          </p>
          <Button type="submit" variant="primary" busy={pending}>
            Lưu cho gói này
          </Button>
        </div>
      )}
    </form>
  );
}
