import { useState } from 'react';
import { agentApi, type Agent, type AgentSettings } from '@/lib/agentApi';
import { useSubmit } from '@/lib/useSubmit';

export type ListField = 'actions' | 'dataScopes' | 'tools' | 'steps';

const toSettings = (agent: Agent): AgentSettings => ({
  name: agent.name,
  icon: agent.icon,
  description: agent.description,
  actions: agent.actions,
  dataScopes: agent.dataScopes,
  tools: agent.tools,
  steps: agent.steps,
  rules: agent.rules,
  ownerUserId: agent.ownerUserId,
  enabled: agent.enabled,
});

/** Cấu hình đang sửa của một agent, chỉ gửi lên khi bấm Lưu. */
export function useAgentForm(agent: Agent, onSaved: () => void) {
  const [draft, setDraft] = useState(() => toSettings(agent));
  const [saved, setSaved] = useState(false);
  const submit = useSubmit(async () => {
    await agentApi.save(agent.departmentId, draft);
    setSaved(true);
    onSaved();
  });

  const set = (patch: Partial<AgentSettings>) => {
    setSaved(false);
    setDraft((now) => ({ ...now, ...patch }));
  };
  const toggle = (field: ListField, value: string) => {
    const list = draft[field];
    set({ [field]: list.includes(value) ? list.filter((v) => v !== value) : [...list, value] });
  };

  return { ...submit, draft, saved, set, toggle };
}

export type AgentForm = ReturnType<typeof useAgentForm>;
