import { useState } from 'react';
import { AgentFields } from '@/components/agent-form/AgentFields';
import { useAgentDraft } from '@/components/agent-form/useAgentDraft';
import { Button } from '@/components/Button';
import { DeptIcon } from '@/components/DeptIcon';
import type { IconName } from '@/components/Icon';
import { SelectField } from '@/components/SelectField';
import type { Agent } from '@/lib/agentApi';
import type { Member } from '@/lib/departments';
import { representativeOptions } from '@/lib/hubs';
import type { TeamDraft } from './useTeamDraft';

type Props = { agent: Agent; team: TeamDraft; people: Member[] };

const OWNER_LABEL = 'Người đại diện (được duyệt và nhận mail)';

/** Một phòng: có vào đội không, ai đại diện, và cấu hình agent nếu muốn sửa trước khi tạo. */
export function AgentRow({ agent, team, people }: Props) {
  const [open, setOpen] = useState(false);
  const inTeam = team.selected.includes(agent.departmentId);
  const settings = team.settingsOf(agent);
  const form = useAgentDraft(settings, (next) => team.edit(agent.departmentId, next));
  const owners = representativeOptions(agent, settings.ownerUserId, people);
  return (
    <li className="grid gap-3 py-3">
      <div className="flex flex-wrap items-end gap-3">
        <label className="flex min-h-11 min-w-0 flex-1 basis-56 items-center gap-3">
          <input
            type="checkbox"
            className="accent-navy size-4 shrink-0"
            checked={inTeam}
            onChange={() => team.toggle(agent.departmentId)}
          />
          <DeptIcon code={agent.departmentCode} icon={settings.icon as IconName} />
          <span className="min-w-0">
            <span className="block font-semibold wrap-break-word">{agent.departmentName}</span>
            <span className="text-muted block text-xs wrap-break-word">{settings.name}</span>
          </span>
        </label>
        {inTeam && (
          <>
            <div className="w-full sm:w-72">
              <SelectField
                label={`Đại diện ${agent.departmentName}`}
                options={owners}
                value={settings.ownerUserId ?? ''}
                onChange={(e) => form.set({ ownerUserId: e.target.value || null })}
              />
            </div>
            <Button className="min-h-11" aria-expanded={open} onClick={() => setOpen(!open)}>
              {open ? 'Thu cấu hình' : 'Sửa cấu hình'}
            </Button>
          </>
        )}
      </div>
      {inTeam && open && <AgentFields form={form} owners={owners} ownerLabel={OWNER_LABEL} />}
    </li>
  );
}
