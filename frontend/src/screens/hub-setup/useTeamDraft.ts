import { useState } from 'react';
import { toSettings, type Agent, type AgentSettings } from '@/lib/agentApi';
import type { NewHub, TeamTemplate } from '@/lib/hubs';

/** Đội đang chọn. Chưa bấm bỏ hay thêm phòng nào thì theo mẫu đội. */
export function useTeamDraft(agents: Agent[], templates: TeamTemplate[]) {
  const [template, setTemplate] = useState(templates[0]?.code ?? '');
  const [picked, setPicked] = useState<string[] | null>(null);
  const [edits, setEdits] = useState<Record<string, AgentSettings>>({});

  const codes = templates.find((t) => t.code === template)?.departmentCodes ?? [];
  const selected = picked ?? agents.filter((a) => codes.includes(a.departmentCode)).map((a) => a.departmentId);

  return {
    template,
    selected,
    chooseTemplate: (code: string) => {
      setTemplate(code);
      setPicked(null);
    },
    toggle: (id: string) => setPicked(selected.includes(id) ? selected.filter((v) => v !== id) : [...selected, id]),
    settingsOf: (agent: Agent) => edits[agent.departmentId] ?? toSettings(agent),
    edit: (id: string, next: AgentSettings) => setEdits((now) => ({ ...now, [id]: next })),
    /** Agent không sửa gì thì để máy chủ chép từ mẫu. */
    members: (): NewHub['agents'] => selected.map((departmentId) => ({ departmentId, config: edits[departmentId] })),
  };
}

export type TeamDraft = ReturnType<typeof useTeamDraft>;
