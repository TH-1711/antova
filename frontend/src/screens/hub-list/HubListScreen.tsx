import { Navigate, useSearchParams } from 'react-router';
import { Alert } from '@/components/Alert';
import { Button } from '@/components/Button';
import { EmptyState } from '@/components/EmptyState';
import { LinkButton } from '@/components/LinkButton';
import { PageHeader } from '@/components/PageHeader';
import { Pagination } from '@/components/Pagination';
import { Panel } from '@/components/Panel';
import { hubApi, hubLink } from '@/lib/hubs';
import { useSession } from '@/lib/session';
import { useQuery } from '@/lib/useQuery';
import { HubTable } from './HubTable';

function Content({ admin }: { admin: boolean }) {
  const [params, setParams] = useSearchParams();
  const page = Math.max(1, Number(params.get('page')) || 1);
  const { data, error, reload } = useQuery(`hubs:${page}`, (signal) => hubApi.list(page, signal));

  if (error && !data) return <Alert action={<Button onClick={reload}>Tải lại</Button>}>{error}</Alert>;
  if (!data) {
    return (
      <p role="status" className="text-muted py-12 text-center">
        Đang tải danh sách Hub…
      </p>
    );
  }
  if (data.data.length === 0) {
    return (
      <Panel>
        <EmptyState
          title="Chưa có gói nào đang tham gia"
          description="Quyết định tham gia một gói thì gói đó có chỗ để tạo Hub."
          action={<LinkButton to="/bids">Đến Quản lý dự thầu</LinkButton>}
        />
      </Panel>
    );
  }
  return (
    <Panel>
      <HubTable rows={data.data} admin={admin} />
      <Pagination page={page} totalPages={data.meta.totalPages} onChange={(p) => setParams({ page: String(p) })} />
    </Panel>
  );
}

/** Link cũ dạng ?bid= chuyển sang trang của gói, giữ nguyên các tham số còn lại. */
function oldLink(params: URLSearchParams) {
  const bidId = params.get('bid');
  if (!bidId) return null;
  const rest = Object.fromEntries([...params].filter(([name]) => name !== 'bid'));
  return <Navigate to={hubLink(bidId, rest)} replace />;
}

export function HubListScreen() {
  const [params] = useSearchParams();
  const admin = useSession()?.user.role === 'ADMIN';
  return (
    oldLink(params) ?? (
      <>
        <PageHeader
          title="AI Hub"
          description="Mỗi gói thầu một đội agent riêng."
          action={
            <div className="flex flex-wrap gap-2">
              <LinkButton to="/ai-hub/ask">Hỏi phòng ban</LinkButton>
              <LinkButton to="/ai-hub/agents">Thư viện mẫu</LinkButton>
              {admin && (
                <LinkButton to="/ai-hub/new" variant="primary">
                  Tạo Hub
                </LinkButton>
              )}
            </div>
          }
        />
        <Content admin={admin} />
      </>
    )
  );
}
