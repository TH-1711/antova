import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import type { HubMember } from '@/lib/hubs';
import { sendApi, type Unclaimed } from '@/lib/hubSend';
import { useSubmit } from '@/lib/useSubmit';

type Props = { bidId: string; members: HubMember[]; onAssigned: () => void };

function Group({ bidId, group, members, onAssigned }: Props & { group: Unclaimed }) {
  const { pending, error, onSubmit } = useSubmit(async (form) => {
    await sendApi.assign(bidId, group.departmentCode, String(form.get('departmentId')));
    onAssigned();
  });
  const options = members
    .filter((m) => m.inTeam)
    .map((m) => ({ value: m.agent.departmentId, label: m.agent.departmentName }));
  return (
    <li className="grid gap-2 py-3">
      <p className="font-semibold">{group.departmentName} không có trong đội</p>
      <ul className="list-disc pl-5">
        {group.requirements.map((r) => (
          <li key={`${r.name}-${r.page}`} className="wrap-break-word">
            {r.name}: {r.condition} (trang {r.page})
          </li>
        ))}
      </ul>
      <form onSubmit={(e) => void onSubmit(e)} className="flex flex-wrap items-end gap-3">
        <div className="w-full sm:w-72">
          <SelectField label="Giao cho phòng" name="departmentId" options={options} />
        </div>
        <Button type="submit" busy={pending}>
          Giao
        </Button>
      </form>
      {error && <Alert>{error}</Alert>}
    </li>
  );
}

export function UnclaimedList({ groups, ...group }: Props & { groups: Unclaimed[] }) {
  if (groups.length === 0) return null;
  return (
    <Panel title="Yêu cầu chưa ai nhận">
      <ul className="divide-line grid divide-y">
        {groups.map((g) => (
          <Group key={g.departmentCode} group={g} {...group} />
        ))}
      </ul>
    </Panel>
  );
}
