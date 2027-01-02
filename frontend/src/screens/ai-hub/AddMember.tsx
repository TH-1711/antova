import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { Panel } from '@/components/Panel';
import { SelectField } from '@/components/SelectField';
import { toSettings, type Agent } from '@/lib/agentApi';
import { hubApi } from '@/lib/hubs';
import { useSubmit } from '@/lib/useSubmit';

type Props = { bidId: string; agents: Agent[]; onAdded: () => void };

/** Thêm một phòng vào đội, cấu hình chép từ thư viện mẫu, trưởng phòng đại diện. */
export function AddMember({ bidId, agents, onAdded }: Props) {
  const { pending, error, onSubmit } = useSubmit(async (form) => {
    const agent = agents.find((a) => a.departmentId === form.get('departmentId'));
    if (!agent) return;
    await hubApi.save(bidId, agent.departmentId, { ...toSettings(agent), ownerUserId: null });
    onAdded();
  });
  return (
    <Panel title="Thêm phòng vào đội">
      <form onSubmit={(e) => void onSubmit(e)} className="grid gap-3">
        <div className="grid items-end gap-3 sm:grid-cols-[minmax(0,20rem)_auto] sm:justify-start">
          <SelectField
            label="Phòng"
            name="departmentId"
            options={agents.map((a) => ({ value: a.departmentId, label: a.departmentName }))}
          />
          <Button type="submit" busy={pending}>
            Thêm vào đội
          </Button>
        </div>
        {error && <Alert>{error}</Alert>}
      </form>
    </Panel>
  );
}
