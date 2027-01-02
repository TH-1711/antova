import { useEffect } from 'react';
import { useUnsavedWarning } from '@/lib/useUnsavedWarning';
import { AgentFields } from '@/components/agent-form/AgentFields';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import type { Agent } from '@/lib/agentApi';
import type { Option } from '@/lib/agentHub';
import { useAgentForm } from './useAgentForm';

type Props = { agent: Agent; owners: Option[]; onSaved: () => void };

export function AgentEditor({ agent, owners, onSaved }: Props) {
  const form = useAgentForm(agent, onSaved);
  const { markDirty, markSaved } = useUnsavedWarning('Cấu hình agent chưa lưu sẽ mất. Rời trang?');
  useEffect(() => {
    if (form.saved) markSaved();
  }, [form.saved, markSaved]);
  const set: typeof form.set = (...patch) => {
    markDirty();
    form.set(...patch);
  };
  return (
    <form onSubmit={(e) => void form.onSubmit(e)} className="grid gap-4">
      {!agent.editable && <p className="text-muted">Bạn chỉ xem được cấu hình của phòng này.</p>}
      <AgentFields
        form={{ ...form, set }}
        owners={owners}
        ownerLabel="Người phụ trách (được duyệt và nhận mail)"
        disabled={!agent.editable}
      />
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
