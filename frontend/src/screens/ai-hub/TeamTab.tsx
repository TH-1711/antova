import { useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { Panel } from '@/components/Panel';
import { agentApi } from '@/lib/agentApi';
import type { Bid } from '@/lib/bids';
import { departmentApi, type Member } from '@/lib/departments';
import { hubApi } from '@/lib/hubs';
import { useSession } from '@/lib/session';
import { useQuery } from '@/lib/useQuery';
import { AddMember } from './AddMember';
import { TeamEditor } from './TeamEditor';
import { TeamList } from './TeamList';

/** Đội của gói. Bid Manager cần thêm danh sách người và cấu hình mẫu để thêm phòng. */
function useTeam(bidId: string, admin: boolean) {
  return useQuery(`team:${bidId}`, async (signal) => {
    const [hub, members, library] = await Promise.all([
      hubApi.get(bidId, signal),
      admin ? departmentApi.members(signal) : Promise.resolve<Member[]>([]),
      admin ? agentApi.list(signal) : Promise.resolve([]),
    ]);
    return { hub, members, library };
  });
}

function NotCreated({ bid, admin }: { bid: Bid; admin: boolean }) {
  return (
    <Panel>
      <EmptyState
        title="Gói này chưa tạo Hub"
        description="Các agent đang chạy bằng cấu hình mẫu của công ty."
        action={
          admin && bid.status === 'PREPARING' ? (
            <LinkButton to={`/ai-hub/new?bid=${bid.id}`} variant="primary">
              Tạo Hub
            </LinkButton>
          ) : undefined
        }
      />
    </Panel>
  );
}

export function TeamTab({ bid }: { bid: Bid }) {
  const admin = useSession()?.user.role === 'ADMIN';
  const [params] = useSearchParams();
  const { data, error, reload } = useTeam(bid.id, admin);

  if (error && !data) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải đội agent…
      </p>
    );
  }
  if (!data.hub.created) return <NotCreated bid={bid} admin={admin} />;

  const { members } = data.hub;
  const open = members.find((m) => m.agent.departmentId === params.get('dept'));
  const outside = data.library.filter(
    (a) => a.departmentActive && !members.some((m) => m.agent.departmentId === a.departmentId),
  );
  return (
    <div className="grid gap-4">
      <p className="text-muted">Thay đổi ở đây áp dụng từ lần chạy sau của agent. Task đã chạy giữ nguyên kết quả.</p>
      {admin && (
        <div className="flex flex-wrap gap-3">
          <LinkButton to={`/ai-hub/new?bid=${bid.id}&step=facts`}>Số liệu chung</LinkButton>
          <LinkButton to={`/ai-hub/new?bid=${bid.id}&step=review`}>Kiểm tra và gửi task</LinkButton>
        </div>
      )}
      {error && <Alert>{error}</Alert>}
      <TeamList bidId={bid.id} members={members} admin={admin} onChanged={reload} />
      {outside.length > 0 && <AddMember bidId={bid.id} agents={outside} onAdded={reload} />}
      {open && (
        <TeamEditor
          key={open.agent.departmentId}
          bidId={bid.id}
          agent={open.agent}
          people={data.members}
          admin={admin}
          onSaved={reload}
        />
      )}
    </div>
  );
}
