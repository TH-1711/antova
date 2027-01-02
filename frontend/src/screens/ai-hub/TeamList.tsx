import { Link } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { ConfirmButton } from '@/components/ConfirmButton';
import { DeptIcon } from '@/components/DeptIcon';
import type { IconName } from '@/components/Icon';
import { Panel } from '@/components/Panel';
import { Tag } from '@/components/Tag';
import { toSettings } from '@/lib/agentApi';
import { hubApi, hubLink, type HubMember } from '@/lib/hubs';
import { useAction } from '@/lib/useAction';

type Props = { bidId: string; members: HubMember[]; admin: boolean; onChanged: () => void };

function Row({ bidId, member, admin, onChanged }: Omit<Props, 'members'> & { member: HubMember }) {
  const { agent, inTeam } = member;
  const { pending, error, run } = useAction();
  const change = (call: () => Promise<unknown>) =>
    void run(async () => {
      await call();
      onChanged();
    });
  return (
    <li className="flex flex-wrap items-center gap-3 py-3">
      <DeptIcon code={agent.departmentCode} icon={agent.icon as IconName} />
      <div className="min-w-0 flex-1 basis-48">
        <p className="font-semibold wrap-break-word">{agent.name}</p>
        <p className="text-muted wrap-break-word">
          {agent.departmentName} · Đại diện: {agent.ownerName ?? 'chưa có ai'}
        </p>
        {error && <Alert>{error}</Alert>}
      </div>
      {!inTeam && <Tag>Đã ra khỏi đội</Tag>}
      <Link
        to={hubLink(bidId, { tab: 'team', dept: agent.departmentId })}
        className="text-primary inline-flex min-h-11 items-center font-semibold hover:underline"
      >
        {agent.editable ? 'Sửa' : 'Xem'} cấu hình
      </Link>
      {admin && inTeam && (
        <ConfirmButton
          label={`Cho phòng ${agent.departmentName} ra khỏi đội`}
          question="Phòng này sẽ không nhận được task mới của gói. Task cũ vẫn giữ."
          busy={pending}
          busyLabel="Đang lưu…"
          onConfirm={() => change(() => hubApi.remove(bidId, agent.departmentId))}
        >
          Cho ra khỏi đội
        </ConfirmButton>
      )}
      {admin && !inTeam && (
        <Button busy={pending} onClick={() => change(() => hubApi.save(bidId, agent.departmentId, toSettings(agent)))}>
          Đưa lại vào đội
        </Button>
      )}
    </li>
  );
}

export function TeamList({ members, ...row }: Props) {
  return (
    <Panel title={`Đội agent · ${members.filter((m) => m.inTeam).length} phòng`}>
      <ul className="divide-line grid divide-y">
        {members.map((m) => (
          <Row key={m.agent.departmentId} member={m} {...row} />
        ))}
      </ul>
    </Panel>
  );
}
