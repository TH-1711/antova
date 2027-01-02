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
import { Team } from './Team';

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

  return (
    <div className="grid gap-4">
      {error && <Alert>{error}</Alert>}
      <Team bid={bid} admin={admin} data={data} openId={params.get('dept')} onChanged={reload} />
    </div>
  );
}
