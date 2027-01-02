import { LinkButton } from '@/components/LinkButton';
import type { Agent } from '@/lib/agentApi';
import type { Bid } from '@/lib/bids';
import type { Member } from '@/lib/departments';
import type { Hub } from '@/lib/hubs';
import { AddMember } from './AddMember';
import { TeamEditor } from './TeamEditor';
import { TeamList } from './TeamList';

type Props = {
  bid: Bid;
  admin: boolean;
  data: { hub: Hub; members: Member[]; library: Agent[] };
  openId: string | null;
  onChanged: () => void;
};

/** Máy chủ chặn đổi đội khi hồ sơ đang khóa, nên lúc đó mọi người chỉ xem. */
export function Team({ bid, admin, data, openId, onChanged }: Props) {
  const locked = bid.lockReason === 'LOCKED';
  const canManage = admin && !locked;
  const members = locked
    ? data.hub.members.map((m) => ({ ...m, agent: { ...m.agent, editable: false } }))
    : data.hub.members;
  const open = members.find((m) => m.agent.departmentId === openId);
  const outside = data.library.filter(
    (a) => a.departmentActive && !members.some((m) => m.agent.departmentId === a.departmentId),
  );
  return (
    <>
      <p className="text-muted">
        {locked
          ? 'Hồ sơ đang khóa nên đội không đổi được. Mở khóa rồi mới sửa.'
          : 'Thay đổi ở đây áp dụng từ lần chạy sau của agent. Task đã chạy giữ nguyên kết quả.'}
      </p>
      {admin && (
        <div className="flex flex-wrap gap-3">
          <LinkButton to={`/ai-hub/new?bid=${bid.id}&step=facts`}>Số liệu chung</LinkButton>
          <LinkButton to={`/ai-hub/new?bid=${bid.id}&step=review`}>Kiểm tra và gửi task</LinkButton>
        </div>
      )}
      <TeamList bidId={bid.id} members={members} admin={canManage} onChanged={onChanged} />
      {!locked && outside.length > 0 && <AddMember bidId={bid.id} agents={outside} onAdded={onChanged} />}
      {open && (
        <TeamEditor
          key={open.agent.departmentId}
          bidId={bid.id}
          agent={open.agent}
          people={data.members}
          admin={canManage}
          onSaved={onChanged}
        />
      )}
    </>
  );
}
