import type { AgentSettings } from '@/lib/agentApi';

export type ListField = 'actions' | 'dataScopes' | 'tools' | 'steps';

/** Sửa cấu hình một agent. Người gọi giữ trạng thái và quyết định lúc nào gửi lên. */
export function useAgentDraft(
  draft: AgentSettings,
  onChange: (next: AgentSettings) => void,
  fields: Record<string, string> = {},
) {
  const set = (patch: Partial<AgentSettings>) => onChange({ ...draft, ...patch });
  const toggle = (field: ListField, value: string) => {
    const list = draft[field];
    set({ [field]: list.includes(value) ? list.filter((v) => v !== value) : [...list, value] });
  };
  return { draft, set, toggle, fields };
}

export type AgentDraft = ReturnType<typeof useAgentDraft>;
