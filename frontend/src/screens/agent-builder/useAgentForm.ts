import { useState } from 'react';
import { useAgentDraft } from '@/components/agent-form/useAgentDraft';
import { agentApi, toSettings, type Agent, type AgentSettings } from '@/lib/agentApi';
import { useSubmit } from '@/lib/useSubmit';

/** Cấu hình mẫu đang sửa của một agent, chỉ gửi lên khi bấm Lưu. */
export function useAgentForm(agent: Agent, onSaved: () => void) {
  const [draft, setDraft] = useState(() => toSettings(agent));
  const [saved, setSaved] = useState(false);
  const submit = useSubmit(async () => {
    await agentApi.save(agent.departmentId, draft);
    setSaved(true);
    onSaved();
  });
  const change = (next: AgentSettings) => {
    setSaved(false);
    setDraft(next);
  };
  return { ...submit, ...useAgentDraft(draft, change, submit.fields), saved };
}
